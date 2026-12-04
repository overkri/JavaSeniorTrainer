package dev.seniortrainer.core.types;

import java.util.Collection;
import java.util.NoSuchElementException;

/**
 * Упражнение m02.ex2: generics и PECS.
 *
 * <p>Реализуйте стек на массиве. Сигнатуры {@link #pushAll(Iterable)} и
 * {@link #popAll(Collection)} уже правильные — разберитесь, почему
 * {@code ? extends E} и {@code ? super E} стоят именно там.</p>
 *
 * <p>Требования: LIFO, автоматическое расширение массива, {@code pop}/{@code peek}
 * на пустом стеке бросают {@link NoSuchElementException}. {@code null}
 * разрешён, если его явно положили.</p>
 */
public final class Stack<E> {

    private static final int INITIAL_CAPACITY = 16;

    private Object[] elements = new Object[INITIAL_CAPACITY];
    private int size;

    public void push(E element) {
        throw new UnsupportedOperationException("TODO m02.ex2: реализуйте push");
    }

    public E pop() {
        throw new UnsupportedOperationException("TODO m02.ex2: реализуйте pop");
    }

    public E peek() {
        throw new UnsupportedOperationException("TODO m02.ex2: реализуйте peek");
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int size() {
        return size;
    }

    /**
     * Кладёт все элементы источника. Источник может быть коллекцией любого
     * подтипа {@code E}: {@code Stack<Number>.pushAll(List<Integer>)}.
     */
    public void pushAll(Iterable<? extends E> source) {
        throw new UnsupportedOperationException("TODO m02.ex2: реализуйте pushAll");
    }

    /**
     * Перекладывает все элементы в приёмник. Приёмник может быть коллекцией
     * любого супертипа {@code E}: {@code Stack<Integer>.popAll(List<Object>)}.
     */
    public void popAll(Collection<? super E> destination) {
        throw new UnsupportedOperationException("TODO m02.ex2: реализуйте popAll");
    }
}
