package dev.seniortrainer.platform.observability;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.slf4j.MDC;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@Timeout(10)
class ContextPropagatingExecutorTest {

    private ExecutorService pool;
    private ContextPropagatingExecutor executor;

    @BeforeEach
    void setUp() {
        pool = Executors.newSingleThreadExecutor();
        executor = new ContextPropagatingExecutor(pool);
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
        TraceContextHolder.clear();
        pool.shutdownNow();
    }

    @Test
    void propagatesMdcAndTraceContext() throws Exception {
        MDC.put("requestId", "req-1");
        TraceContextHolder.set(new TraceContext("trace-1", "span-1"));

        CompletableFuture<String> result = new CompletableFuture<>();
        executor.execute(() -> result.complete(
                MDC.get("requestId") + "|" + TraceContextHolder.current().orElseThrow()));

        assertThat(result.get(1, TimeUnit.SECONDS))
                .isEqualTo("req-1|TraceContext[traceId=trace-1, spanId=span-1]");
    }

    @Test
    void clearsWorkerContextAfterWrappedTask() throws Exception {
        MDC.put("requestId", "req-1");
        TraceContextHolder.set(new TraceContext("trace-1", "span-1"));

        CountDownLatch executed = new CountDownLatch(1);
        executor.execute(executed::countDown);
        assertThat(executed.await(1, TimeUnit.SECONDS)).isTrue();

        String leaked = pool.submit(() ->
                        MDC.get("requestId") + "|" + TraceContextHolder.current())
                .get(1, TimeUnit.SECONDS);

        assertThat(leaked).isEqualTo("null|Optional.empty");
    }

    @Test
    void clearsContextEvenWhenTaskThrows() throws Exception {
        MDC.put("requestId", "req-1");
        TraceContextHolder.set(new TraceContext("trace-1", "span-1"));

        CountDownLatch executed = new CountDownLatch(1);
        executor.execute(() -> {
            try {
                throw new IllegalStateException("boom");
            } finally {
                executed.countDown();
            }
        });
        assertThat(executed.await(1, TimeUnit.SECONDS)).isTrue();

        String leaked = pool.submit(() ->
                        MDC.get("requestId") + "|" + TraceContextHolder.current())
                .get(1, TimeUnit.SECONDS);

        assertThat(leaked).isEqualTo("null|Optional.empty");
    }

    @Test
    void propagatesContextIntoNestedSubmission() throws Exception {
        MDC.put("requestId", "req-1");
        TraceContextHolder.set(new TraceContext("trace-1", "span-1"));

        CompletableFuture<String> nested = new CompletableFuture<>();
        executor.execute(() -> executor.execute(() ->
                nested.complete(MDC.get("requestId") + "|" + TraceContextHolder.current().orElseThrow())));

        assertThat(nested.get(2, TimeUnit.SECONDS))
                .isEqualTo("req-1|TraceContext[traceId=trace-1, spanId=span-1]");
    }
}
