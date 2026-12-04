package dev.seniortrainer.core.async;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;

/**
 * Упражнение m04.ex1: CompletableFuture без блокировок.
 *
 * <p>Соберите профиль пользователя из двух асинхронных источников:</p>
 * <ul>
 *   <li>{@code userLoader} — обязательный, его ошибка должна проваливать весь
 *       результат;</li>
 *   <li>{@code ordersLoader} — необязательный, при ошибке подставляется пустой
 *       список;</li>
 *   <li>оба загрузчика должны быть вызваны сразу, не дожидаясь друг друга;</li>
 *   <li>зависимые стадии выполняются на переданном {@code executor};</li>
 *   <li>если результат не готов за {@code timeout}, будущее завершается
 *       {@link java.util.concurrent.TimeoutException}.</li>
 * </ul>
 *
 * <p>Запрещено блокировать поток вызова через {@code join()}/{@code get()}.</p>
 */
public final class ProfileAggregator {

    private final Function<Long, CompletableFuture<User>> userLoader;
    private final Function<Long, CompletableFuture<List<Order>>> ordersLoader;
    private final Executor executor;
    private final Duration timeout;

    public ProfileAggregator(
            Function<Long, CompletableFuture<User>> userLoader,
            Function<Long, CompletableFuture<List<Order>>> ordersLoader,
            Executor executor,
            Duration timeout) {
        this.userLoader = Objects.requireNonNull(userLoader, "userLoader");
        this.ordersLoader = Objects.requireNonNull(ordersLoader, "ordersLoader");
        this.executor = Objects.requireNonNull(executor, "executor");
        this.timeout = Objects.requireNonNull(timeout, "timeout");
    }

    public CompletableFuture<Profile> load(long userId) {
        throw new UnsupportedOperationException("TODO m04.ex1: реализуйте асинхронную агрегацию");
    }
}
