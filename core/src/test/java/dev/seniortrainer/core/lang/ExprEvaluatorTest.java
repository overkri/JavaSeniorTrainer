package dev.seniortrainer.core.lang;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExprEvaluatorTest {

    @Test
    void evaluatesNestedExpression() {
        Expr expression = new Add(new Num(3), new Mul(new Num(2), new Num(2)));

        assertThat(ExprEvaluator.eval(expression)).isEqualTo(7);
    }

    @Test
    void evaluatesDoubleNegation() {
        assertThat(ExprEvaluator.eval(new Neg(new Neg(new Num(5))))).isEqualTo(5);
    }

    @Test
    void reportsLongOverflowInsteadOfSilentlyWrapping() {
        Expr expression = new Add(new Num(Long.MAX_VALUE), new Num(1));

        assertThatThrownBy(() -> ExprEvaluator.eval(expression))
                .isInstanceOf(ArithmeticException.class);
    }

    @Test
    void describesNullAndNumbers() {
        assertThat(ExprEvaluator.describe(null)).isEqualTo("null");
        assertThat(ExprEvaluator.describe(new Num(0))).isEqualTo("zero");
        assertThat(ExprEvaluator.describe(new Num(7))).isEqualTo("number 7");
    }

    @Test
    void recognizesConstantFoldingPatterns() {
        assertThat(ExprEvaluator.describe(new Add(new Num(2), new Num(3))))
                .isEqualTo("constant sum 5");
        assertThat(ExprEvaluator.describe(new Mul(new Num(2), new Num(3))))
                .isEqualTo("product");
        assertThat(ExprEvaluator.describe(new Neg(new Num(1))))
                .isEqualTo("negation");
    }

    @Test
    void fallsBackToGeneralPatterns() {
        Expr nested = new Add(new Add(new Num(1), new Num(2)), new Num(3));
        Expr mixed = new Add(new Num(2), new Mul(new Num(3), new Num(4)));

        assertThat(ExprEvaluator.describe(nested)).isEqualTo("sum");
        assertThat(ExprEvaluator.describe(mixed)).isEqualTo("sum");
    }
}
