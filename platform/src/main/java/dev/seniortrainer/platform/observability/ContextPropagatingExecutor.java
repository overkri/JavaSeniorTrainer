package dev.seniortrainer.platform.observability;

import java.util.Objects;
import java.util.concurrent.Executor;

/**
 * Упражнение m11.ex1: проброс контекста в пул потоков.
 *
 * <p>Оберните {@link Executor} так, чтобы задача, отправленная из потока с
 * заполненным MDC и {@link TraceContext}, видела тот же контекст внутри.
 * Требования:</p>
 * <ul>
 *   <li>снимок делается в момент {@code execute}, а не в момент выполнения;</li>
 *   <li>после задачи контекст потока-исполнителя очищается, даже если задача
 *       бросила исключение;</li>
 *   <li>задача без контекста не должна «наследовать» контекст предыдущей задачи
 *       из пула;</li>
 *   <li>вложенная отправка задачи из уже восстановленного контекста должна
 *       работать.</li>
 * </ul>
 *
 * <p>В продакшене это делают через {@code TaskDecorator} в Spring, обёртки
 * Micrometer/OpenTelemetry или context-propagation library. Здесь важно понять
 * механику: capture → restore → clear.</p>
 */
public final class ContextPropagatingExecutor implements Executor {

    private final Executor delegate;

    public ContextPropagatingExecutor(Executor delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    @Override
    public void execute(Runnable command) {
        throw new UnsupportedOperationException("TODO m11.ex1: реализуйте проброс контекста");
    }
}
