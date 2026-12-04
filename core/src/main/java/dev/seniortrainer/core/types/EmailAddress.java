package dev.seniortrainer.core.types;

import java.util.Locale;
import java.util.Objects;

/**
 * Упражнение m02.ex1: контракт equals/hashCode.
 *
 * <p>Конструктор уже нормализует значение: убирает пробелы по краям и
 * приводит к нижнему регистру через {@link Locale#ROOT}. Вам нужно завершить
 * контракт равенства так, чтобы объект можно было безопасно класть в
 * {@code HashSet}/{@code HashMap} и сравнивать с ним без сюрпризов.</p>
 *
 * <p>Требования:</p>
 * <ul>
 *   <li>{@code equals} рефлексивен, симметричен, транзитивен и возвращает
 *       {@code false} для {@code null} и объектов другого типа;</li>
 *   <li>{@code hashCode} согласован с {@code equals};</li>
 *   <li>{@code toString} возвращает нормализованное значение.</li>
 * </ul>
 */
public final class EmailAddress {

    private final String value;

    public EmailAddress(String value) {
        this.value = normalize(value);
    }

    private static String normalize(String raw) {
        String trimmed = Objects.requireNonNull(raw, "value").trim();
        if (trimmed.isBlank() || !trimmed.contains("@")) {
            throw new IllegalArgumentException("Некорректный email: " + raw);
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        throw new UnsupportedOperationException("TODO m02.ex1: реализуйте equals");
    }

    @Override
    public int hashCode() {
        throw new UnsupportedOperationException("TODO m02.ex1: реализуйте hashCode");
    }

    @Override
    public String toString() {
        throw new UnsupportedOperationException("TODO m02.ex1: реализуйте toString");
    }
}
