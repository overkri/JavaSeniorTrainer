package dev.seniortrainer.core.lang;

/**
 * Упражнение m01.ex1: pattern matching для sealed-иерархии.
 *
 * <p>Реализуйте оба метода через {@code switch} с record-паттернами.
 * В {@link #eval(Expr)} используйте {@link Math#addExact(long, long)} и
 * {@link Math#multiplyExact(long, long)}, чтобы переполнение не проходило молча.
 * В {@link #describe(Expr)} нужны guard-условия и {@code case null}.</p>
 *
 * <p>Ожидаемые строки описания смотрите в тестах
 * {@code ExprEvaluatorTest}. Подсказка: сначала разберите константные
 * подвыражения, затем общий случай.</p>
 */
public final class ExprEvaluator {

    private ExprEvaluator() {
    }

    public static long eval(Expr expr) {
        throw new UnsupportedOperationException("TODO m01.ex1: реализуйте eval через pattern matching");
    }

    public static String describe(Expr expr) {
        throw new UnsupportedOperationException("TODO m01.ex1: реализуйте describe через pattern matching");
    }
}
