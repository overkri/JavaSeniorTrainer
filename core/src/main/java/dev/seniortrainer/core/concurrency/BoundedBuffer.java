package dev.seniortrainer.core.concurrency;

import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Упражнение m03.ex2: waiting/notification через {@link Condition}.
 *
 * <p>Реализуйте ограниченный буфер (классическая задача producer-consumer).
 * {@link #put(Object)} ждёт, пока появится место; {@link #take()} ждёт, пока
 * появится элемент. Оба метода обязаны корректно реагировать на прерывание,
 * не терять элементы и не будить «не тот» поток.</p>
 *
 * <p>Подсказки:</p>
 * <ul>
 *   <li>используйте {@code while}, а не {@code if} вокруг {@code await()};</li>
 *   <li>после изменения состояния вызывайте {@code signal()} или
 *       {@code signalAll()} у противоположного условия;</li>
 *   <li>освобождайте lock в {@code finally}.</li>
 * </ul>
 */
public final class BoundedBuffer<E> {

    private final Object[] items;
    private final ReentrantLock lock = new ReentrantLock();
    private final Condition notEmpty = lock.newCondition();
    private final Condition notFull = lock.newCondition();

    private int head;
    private int tail;
    private int count;

    public BoundedBuffer(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be > 0");
        }
        this.items = new Object[capacity];
    }

    public void put(E item) throws InterruptedException {
        throw new UnsupportedOperationException("TODO m03.ex2: реализуйте put");
    }

    public E take() throws InterruptedException {
        throw new UnsupportedOperationException("TODO m03.ex2: реализуйте take");
    }

    public int size() {
        return count;
    }
}
