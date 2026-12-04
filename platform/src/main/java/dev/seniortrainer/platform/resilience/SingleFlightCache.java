package dev.seniortrainer.platform.resilience;

import java.util.Objects;
import java.util.function.Function;

/**
 * Упражнение m12.ex1: single-flight cache.
 *
 * <p>Кэш должен гарантировать, что при одновременном промахе по одному ключу
 * загрузчик вызовется ровно один раз, а остальные потоки дождутся результата.
 * Успешное значение кэшируется. Ошибка не кэшируется: следующий вызов должен
 * попробовать снова. Загрузчик не имеет права возвращать {@code null}.</p>
 *
 * <p>Этот приём — основа защиты от cache stampede. В продакшене вместо
 * самодельного кэша обычно берут Caffeine, но принцип тот же.</p>
 */
public final class SingleFlightCache<K, V> {

    private final Function<K, V> loader;

    public SingleFlightCache(Function<K, V> loader) {
        this.loader = Objects.requireNonNull(loader, "loader");
    }

    public V get(K key) {
        throw new UnsupportedOperationException("TODO m12.ex1: реализуйте single-flight");
    }
}
