package dev.seniortrainer.platform.observability;

import java.util.Objects;
import java.util.concurrent.Executor;

public final class ContextPropagatingExecutor implements Executor {

    private final Executor delegate;

    public ContextPropagatingExecutor(Executor delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    @Override
    public void execute(Runnable command) {
        Objects.requireNonNull(command, "command");
        ContextSnapshot snapshot = ContextSnapshot.capture();
        delegate.execute(() -> {
            try {
                snapshot.restore();
                command.run();
            } finally {
                snapshot.clear();
            }
        });
    }
}
