package dev.seniortrainer.core.concurrency;

/**
 * Упражнение m03.ex1: безопасная публикация и ленивая инициализация.
 *
 * <p>Сделайте {@link #getInstance()} корректным для многопоточного доступа.
 * Классический double-checked locking требует {@code volatile}; holder-idiom
 * обходится без него. Тест запускает десятки потоков одновременно и проверяет,
 * что все получили один и тот же экземпляр.</p>
 */
public final class SafeSingleton {

    private static SafeSingleton instance;

    private SafeSingleton() {
    }

    public static SafeSingleton getInstance() {
        throw new UnsupportedOperationException("TODO m03.ex1: реализуйте потокобезопасный getInstance");
    }
}
