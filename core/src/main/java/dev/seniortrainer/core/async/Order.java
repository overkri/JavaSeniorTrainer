package dev.seniortrainer.core.async;

import java.math.BigDecimal;

public record Order(long id, long userId, BigDecimal total) {
}
