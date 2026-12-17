package airhacks.zdb.query.control;

import java.util.List;

/// A value or condition that a question computes for a row or for a group of rows.
public sealed interface Expression {

    record Literal(Object value) implements Expression {
    }

    record Column(String qualifier, String name) implements Expression {
    }

    record Parameter(int position) implements Expression {
    }

    record Negation(Expression operand) implements Expression {
    }

    /// One of `+`, `-`, `*`, `/` and `||`.
    record Arithmetic(String operator, Expression left, Expression right) implements Expression {
    }

    record Comparison(String operator, Expression left, Expression right) implements Expression {
    }

    record Not(Expression operand) implements Expression {
    }

    record And(Expression left, Expression right) implements Expression {
    }

    record Or(Expression left, Expression right) implements Expression {
    }

    record IsNull(Expression operand, boolean negated) implements Expression {
    }

    record Between(Expression operand, Expression low, Expression high, boolean negated) implements Expression {
    }

    record Like(Expression operand, Expression pattern, Expression escape, boolean negated) implements Expression {
    }

    record InList(Expression operand, List<Expression> candidates, boolean negated) implements Expression {
    }

    record InQuestion(Expression operand, Question question, boolean negated) implements Expression {
    }

    record Exists(Question question) implements Expression {
    }

    /// A question inside a question that gives one value.
    record Scalar(Question question) implements Expression {
    }

    record Call(String name, List<Expression> arguments) implements Expression {
    }

    /// A total over the rows of a group; `argument` is null for the count of rows.
    record Total(String name, Expression argument, boolean distinct) implements Expression {
    }

    record Cast(Expression operand, String type) implements Expression {
    }

    record When(Expression condition, Expression result) {
    }

    record Case(List<When> whens, Expression otherwise) implements Expression {
    }

    record RowNumber() implements Expression {
    }

    /// Every column, or every column of one table; valid only as a selected item.
    record Star(String qualifier) implements Expression {
    }
}
