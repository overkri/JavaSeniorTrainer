package dev.seniortrainer.data.sql;

import java.time.Instant;

public record OrderRow(long id, Instant createdAt, String customer) {
}
