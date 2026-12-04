package dev.seniortrainer.core.lang;

public final class ExprEvaluator {

    private ExprEvaluator() {
    }

    public static long eval(Expr expr) {
        return switch (expr) {
            case Num(long value) -> value;
            case Add(Expr left, Expr right) -> Math.addExact(eval(left), eval(right));
            case Mul(Expr left, Expr right) -> Math.multiplyExact(eval(left), eval(right));
            case Neg(Expr nested) -> Math.negateExact(eval(nested));
        };
    }

    public static String describe(Expr expr) {
        return switch (expr) {
            case null -> "null";
            case Num(long value) when value == 0 -> "zero";
            case Num(long value) -> "number " + value;
            case Add(Num(long left), Num(long right)) -> "constant sum " + (left + right);
            case Add(Expr left, Expr right) -> "sum";
            case Mul(Expr left, Expr right) -> "product";
            case Neg(Expr nested) -> "negation";
        };
    }
}
