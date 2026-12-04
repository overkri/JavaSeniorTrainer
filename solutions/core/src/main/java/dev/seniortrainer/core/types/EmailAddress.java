package dev.seniortrainer.core.types;

import java.util.Locale;
import java.util.Objects;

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
        if (this == other) {
            return true;
        }
        return other instanceof EmailAddress that && value.equals(that.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return value;
    }
}
