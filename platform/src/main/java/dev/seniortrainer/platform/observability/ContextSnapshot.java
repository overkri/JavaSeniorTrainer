package dev.seniortrainer.platform.observability;

import org.slf4j.MDC;

import java.util.Map;

/**
 * Снимок контекста, который нужно протащить через границу потока.
 *
 * <p>{@link MDC} и {@link TraceContextHolder} — это {@link ThreadLocal}, поэтому
 * при передаче задачи в пул они не переезжают автоматически. Снимок делается в
 * потоке-отправителе, а восстанавливается в потоке-исполнителе.</p>
 */
public record ContextSnapshot(Map<String, String> mdc, TraceContext traceContext) {

    public static ContextSnapshot capture() {
        Map<String, String> mdc = MDC.getCopyOfContextMap();
        return new ContextSnapshot(
                mdc == null ? Map.of() : Map.copyOf(mdc),
                TraceContextHolder.current().orElse(null));
    }

    public void restore() {
        if (mdc.isEmpty()) {
            MDC.clear();
        } else {
            MDC.setContextMap(mdc);
        }
        TraceContextHolder.set(traceContext);
    }

    public void clear() {
        MDC.clear();
        TraceContextHolder.clear();
    }
}
