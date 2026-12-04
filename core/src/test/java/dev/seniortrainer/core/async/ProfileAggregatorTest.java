package dev.seniortrainer.core.async;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Timeout(10)
class ProfileAggregatorTest {

    private ExecutorService executor;

    @BeforeEach
    void setUp() {
        executor = Executors.newFixedThreadPool(4);
    }

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
    }

    @Test
    void callsBothLoadersWithoutWaitingForEachOther() throws Exception {
        CompletableFuture<User> userFuture = new CompletableFuture<>();
        CompletableFuture<List<Order>> ordersFuture = new CompletableFuture<>();
        AtomicBoolean userCalled = new AtomicBoolean();
        AtomicBoolean ordersCalled = new AtomicBoolean();

        ProfileAggregator aggregator = new ProfileAggregator(
                id -> {
                    userCalled.set(true);
                    return userFuture;
                },
                id -> {
                    ordersCalled.set(true);
                    return ordersFuture;
                },
                executor,
                Duration.ofSeconds(1));

        CompletableFuture<Profile> result = aggregator.load(1L);

        assertThat(userCalled).isTrue();
        assertThat(ordersCalled).isTrue();
        assertThat(result.isDone()).isFalse();

        userFuture.complete(new User(1L, "Alice"));
        ordersFuture.complete(List.of(new Order(10L, 1L, new BigDecimal("99.90"))));

        Profile profile = result.get(1, TimeUnit.SECONDS);
        assertThat(profile.user().name()).isEqualTo("Alice");
        assertThat(profile.orders()).hasSize(1);
    }

    @Test
    void fallsBackToEmptyOrdersWhenOrdersFail() throws Exception {
        ProfileAggregator aggregator = new ProfileAggregator(
                id -> CompletableFuture.completedFuture(new User(id, "Alice")),
                id -> CompletableFuture.failedFuture(new IllegalStateException("orders down")),
                executor,
                Duration.ofSeconds(1));

        Profile profile = aggregator.load(1L).get(1, TimeUnit.SECONDS);

        assertThat(profile.user().name()).isEqualTo("Alice");
        assertThat(profile.orders()).isEmpty();
    }

    @Test
    void failsWhenUserLoaderFails() {
        ProfileAggregator aggregator = new ProfileAggregator(
                id -> CompletableFuture.failedFuture(new IllegalStateException("user down")),
                id -> CompletableFuture.completedFuture(List.of()),
                executor,
                Duration.ofSeconds(1));

        assertThatThrownBy(() -> aggregator.load(1L).get(1, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    void timesOutWhenLoadersNeverComplete() {
        ProfileAggregator aggregator = new ProfileAggregator(
                id -> new CompletableFuture<>(),
                id -> new CompletableFuture<>(),
                executor,
                Duration.ofMillis(100));

        assertThatThrownBy(() -> aggregator.load(1L).get(2, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(TimeoutException.class);
    }
}
