package dev.seniortrainer.core.async;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

public final class ProfileAggregator {

    private final Function<Long, CompletableFuture<User>> userLoader;
    private final Function<Long, CompletableFuture<List<Order>>> ordersLoader;
    private final Executor executor;
    private final Duration timeout;

    public ProfileAggregator(
            Function<Long, CompletableFuture<User>> userLoader,
            Function<Long, CompletableFuture<List<Order>>> ordersLoader,
            Executor executor,
            Duration timeout) {
        this.userLoader = Objects.requireNonNull(userLoader, "userLoader");
        this.ordersLoader = Objects.requireNonNull(ordersLoader, "ordersLoader");
        this.executor = Objects.requireNonNull(executor, "executor");
        this.timeout = Objects.requireNonNull(timeout, "timeout");
    }

    public CompletableFuture<Profile> load(long userId) {
        CompletableFuture<User> user = userLoader.apply(userId);
        CompletableFuture<List<Order>> orders = ordersLoader.apply(userId)
                .exceptionally(failure -> List.of());

        return user.thenCombineAsync(orders, Profile::new, executor)
                .orTimeout(timeout.toMillis(), TimeUnit.MILLISECONDS);
    }
}
