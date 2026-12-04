package dev.seniortrainer.core.types;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StackTest {

    @Test
    void worksAsLifo() {
        Stack<String> stack = new Stack<>();
        stack.push("a");
        stack.push("b");
        stack.push("c");

        assertThat(stack.size()).isEqualTo(3);
        assertThat(stack.peek()).isEqualTo("c");
        assertThat(stack.pop()).isEqualTo("c");
        assertThat(stack.pop()).isEqualTo("b");
        assertThat(stack.pop()).isEqualTo("a");
        assertThat(stack.isEmpty()).isTrue();
    }

    @Test
    void growsBeyondInitialCapacity() {
        Stack<Integer> stack = new Stack<>();
        for (int i = 0; i < 1000; i++) {
            stack.push(i);
        }

        assertThat(stack.size()).isEqualTo(1000);
        for (int i = 999; i >= 0; i--) {
            assertThat(stack.pop()).isEqualTo(i);
        }
    }

    @Test
    void rejectsPopAndPeekOnEmptyStack() {
        Stack<Integer> stack = new Stack<>();

        assertThatThrownBy(stack::pop).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(stack::peek).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void pecSWildcardsAllowCovariantPushAndContravariantPop() {
        Stack<Number> stack = new Stack<>();
        stack.pushAll(List.of(1, 2L, 3.0));

        List<Object> destination = new ArrayList<>();
        stack.popAll(destination);

        assertThat(destination).containsExactly(3.0, 2L, 1);
    }
}
