package dev.seniortrainer.core.types;

import java.util.Arrays;
import java.util.Collection;
import java.util.NoSuchElementException;

public final class Stack<E> {

    private static final int INITIAL_CAPACITY = 16;

    private Object[] elements = new Object[INITIAL_CAPACITY];
    private int size;

    public void push(E element) {
        if (size == elements.length) {
            elements = Arrays.copyOf(elements, elements.length * 2);
        }
        elements[size++] = element;
    }

    @SuppressWarnings("unchecked")
    public E pop() {
        if (size == 0) {
            throw new NoSuchElementException("stack is empty");
        }
        E element = (E) elements[--size];
        elements[size] = null;
        return element;
    }

    @SuppressWarnings("unchecked")
    public E peek() {
        if (size == 0) {
            throw new NoSuchElementException("stack is empty");
        }
        return (E) elements[size - 1];
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int size() {
        return size;
    }

    public void pushAll(Iterable<? extends E> source) {
        for (E element : source) {
            push(element);
        }
    }

    public void popAll(Collection<? super E> destination) {
        while (!isEmpty()) {
            destination.add(pop());
        }
    }
}
