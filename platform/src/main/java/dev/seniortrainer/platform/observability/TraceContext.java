package dev.seniortrainer.platform.observability;

import java.util.Objects;

public record TraceContext(String traceId, String spanId) {

    public TraceContext {
        Objects.requireNonNull(traceId, "traceId");
        Objects.requireNonNull(spanId, "spanId");
    }
}
