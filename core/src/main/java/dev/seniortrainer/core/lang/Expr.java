package dev.seniortrainer.core.lang;

/**
 * Упражнение m01.ex1.
 *
 * <p>Замкнутая иерархия выражений. Компилятор знает все реализации, поэтому
 * {@code switch} по {@code Expr} обязан быть исчерпывающим.</p>
 */
public sealed interface Expr permits Num, Add, Mul, Neg {
}
