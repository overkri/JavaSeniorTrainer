package dev.seniortrainer.platform.resilience;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Timeout(20)
class SingleFlightCacheTest {

    @Test
    void loadsOnceForConcurrentRequestsOfTheSameKey() throws Exception {
        AtomicInteger loads = new AtomicInteger();
        SingleFlightCache<String, String> cache = new SingleFlightCache<>(key -> {
            loads.incrementAndGet();
            sleep(150);
            return key + "-value";
        });

        int threadCount = 32;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < threadCount; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return cache.get("same-key");
                }));
            }

            start.countDown();
            for (Future<String> future : futures) {
                assertThat(future.get(10, TimeUnit.SECONDS)).isEqualTo("same-key-value");
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(loads).hasValue(1);
    }

    @Test
    void cachesSuccessfulValue() {
        AtomicInteger loads = new AtomicInteger();
        SingleFlightCache<String, String> cache = new SingleFlightCache<>(key -> {
            loads.incrementAndGet();
            return "value";
        });

        assertThat(cache.get("k")).isEqualTo("value");
        assertThat(cache.get("k")).isEqualTo("value");
        assertThat(loads).hasValue(1);
    }

    @Test
    void retriesAfterFailureInsteadOfCachingIt() {
        AtomicInteger attempts = new AtomicInteger();
        SingleFlightCache<String, String> cache = new SingleFlightCache<>(key -> {
            if (attempts.incrementAndGet() == 1) {
                throw new IllegalStateException("loader down");
            }
            return "recovered";
        });

        assertThatThrownBy(() -> cache.get("k")).isInstanceOf(RuntimeException.class);
        assertThat(cache.get("k")).isEqualTo("recovered");
        assertThat(attempts).hasValue(2);
    }

    @Test
    void loadsDifferentKeysIndependently() {
        AtomicInteger loads = new AtomicInteger();
        SingleFlightCache<Integer, String> cache = new SingleFlightCache<>(key -> {
            loads.incrementAndGet();
            return "v" + key;
        });

        for (int key = 0; key < 10; key++) {
            assertThat(cache.get(key)).isEqualTo("v" + key);
        }

        assertThat(loads).hasValue(10);
    }

    @Test
    void rejectsNullValueFromLoader() {
        SingleFlightCache<String, String> cache = new SingleFlightCache<>(key -> null);

        assertThatThrownBy(() -> cache.get("k")).isInstanceOf(RuntimeException.class);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
