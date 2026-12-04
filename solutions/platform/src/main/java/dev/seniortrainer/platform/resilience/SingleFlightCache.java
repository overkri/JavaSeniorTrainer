package dev.seniortrainer.platform.resilience;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public final class SingleFlightCache<K, V> {

    private final Function<K, V> loader;
    private final ConcurrentHashMap<K, V> cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<K, CompletableFuture<V>> inFlight = new ConcurrentHashMap<>();

    public SingleFlightCache(Function<K, V> loader) {
        this.loader = Objects.requireNonNull(loader, "loader");
    }

    public V get(K key) {
        Objects.requireNonNull(key, "key");

        V cached = cache.get(key);
        if (cached != null) {
            return cached;
        }

        CompletableFuture<V> future = new CompletableFuture<>();
        CompletableFuture<V> existing = inFlight.putIfAbsent(key, future);
        if (existing != null) {
            return existing.join();
        }

        try {
            V value = Objects.requireNonNull(loader.apply(key), "loader returned null");
            cache.put(key, value);
            future.complete(value);
            return value;
        } catch (Throwable failure) {
            future.completeExceptionally(failure);
            if (failure instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            if (failure instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException(failure);
        } finally {
            inFlight.remove(key, future);
        }
    }
}
