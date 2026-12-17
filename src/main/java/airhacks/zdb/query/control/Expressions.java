package airhacks.zdb.query.control;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import airhacks.zdb.query.control.Expression.And;
import airhacks.zdb.query.control.Expression.Arithmetic;
import airhacks.zdb.query.control.Expression.Between;
import airhacks.zdb.query.control.Expression.Call;
import airhacks.zdb.query.control.Expression.Case;
import airhacks.zdb.query.control.Expression.Cast;
import airhacks.zdb.query.control.Expression.Column;
import airhacks.zdb.query.control.Expression.Comparison;
import airhacks.zdb.query.control.Expression.InList;
import airhacks.zdb.query.control.Expression.InQuestion;
import airhacks.zdb.query.control.Expression.IsNull;
import airhacks.zdb.query.control.Expression.Like;
import airhacks.zdb.query.control.Expression.Negation;
import airhacks.zdb.query.control.Expression.Not;
import airhacks.zdb.query.control.Expression.Or;
import airhacks.zdb.query.control.Expression.Total;

/// Walks the parts of a computed value. A question inside the value is not a part: it has its own rows.
public interface Expressions {

    static List<Expression> children(Expression expression) {
        return switch (expression) {
            case Negation(var operand) -> List.of(operand);
            case Arithmetic(var _, var left, var right) -> List.of(left, right);
            case Comparison(var _, var left, var right) -> List.of(left, right);
            case Not(var operand) -> List.of(operand);
            case And(var left, var right) -> List.of(left, right);
            case Or(var left, var right) -> List.of(left, right);
            case IsNull(var operand, var _) -> List.of(operand);
            case Between(var operand, var low, var high, var _) -> List.of(operand, low, high);
            case Like(var operand, var pattern, var escape, var _) -> escape == null ? List.of(operand, pattern) : List.of(operand, pattern, escape);
            case InList(var operand, var candidates, var _) -> Stream.concat(Stream.of(operand), candidates.stream()).toList();
            case InQuestion(var operand, var _, var _) -> List.of(operand);
            case Call(var _, var arguments) -> arguments;
            case Total(var _, var argument, var _) -> argument == null ? List.of() : List.of(argument);
            case Cast(var operand, var _) -> List.of(operand);
            case Case(var whens, var otherwise) -> caseParts(whens, otherwise);
            default -> List.of();
        };
    }

    static List<Expression> caseParts(List<Expression.When> whens, Expression otherwise) {
        var parts = new ArrayList<Expression>();
        whens.forEach(when -> parts.addAll(List.of(when.condition(), when.result())));
        parts.add(otherwise);
        return parts;
    }

    static boolean containsTotal(Expression expression) {
        return expression instanceof Total || children(expression).stream().anyMatch(Expressions::containsTotal);
    }

    /// The first column that the value names outside a total.
    static Optional<Column> firstColumnOutsideTotal(Expression expression) {
        return switch (expression) {
            case Column column -> Optional.of(column);
            case Total _ -> Optional.empty();
            default -> children(expression).stream().map(Expressions::firstColumnOutsideTotal).flatMap(Optional::stream).findFirst();
        };
    }
}
