package dev.seniortrainer.platform.resilience;

import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Упражнение m12.ex2: token bucket rate limiter.
 *
 * <p>Ведро ёмкостью {@code capacity} пополняется со скоростью
 * {@code refillPerSecond} токенов в секунду. {@link #tryAcquire()} забирает
 * один токен, если он есть, и возвращает {@code true}; иначе {@code false} без
 * блокировки. Время берётся из {@code nanoTime}, чтобы тесты могли подменить
 * часы.</p>
 *
 * <p>Требования: потокобезопасность, отсутствие накопления больше ёмкости,
 * корректная работа при переводе наносекунд в секунды.</p>
 */
public final class TokenBucket {

    private final int capacity;
    private final double refillPerSecond;
    private final LongSupplier nanoTime;

    private double tokens;
    private long lastRefillNanos;

    public TokenBucket(int capacity, double refillPerSecond, LongSupplier nanoTime) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be > 0");
        }
        if (refillPerSecond <= 0) {
            throw new IllegalArgumentException("refillPerSecond must be > 0");
        }
        this.capacity = capacity;
        this.refillPerSecond = refillPerSecond;
        this.nanoTime = Objects.requireNonNull(nanoTime, "nanoTime");
        this.tokens = capacity;
        this.lastRefillNanos = nanoTime.getAsLong();
    }

    public boolean tryAcquire() {
        throw new UnsupportedOperationException("TODO m12.ex2: реализуйте token bucket");
    }
}
