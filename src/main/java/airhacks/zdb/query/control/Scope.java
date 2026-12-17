package airhacks.zdb.query.control;

import java.util.List;
import java.util.stream.IntStream;
import airhacks.zdb.schema.control.Rejection.Reason;
import airhacks.zdb.schema.entity.Column.Kind;

/// The columns a computed value can name, with the row they stand for.
/// A scope without a row only tells whether a name is valid and what kind of value it gives.
/// `outer` is the scope of the question around a question inside it; `group` holds the rows a total runs over.
public record Scope(List<Field> fields, List<Object> row, Scope outer, List<List<Object>> group, long rowNumber) {

    public record Field(String qualifier, String name, Kind kind) {

        boolean answersTo(Expression.Column column) {
            return this.name.equals(column.name()) && (column.qualifier() == null || column.qualifier().equals(this.qualifier));
        }
    }

    record Position(Scope scope, int index) {

        Field field() {
            return this.scope.fields.get(this.index);
        }

        Object value() {
            return this.scope.row == null ? null : this.scope.row.get(this.index);
        }

        boolean isSameAs(Position other) {
            return this.scope.fields == other.scope.fields && this.index == other.index;
        }
    }

    public static Scope of(List<Field> fields, Scope outer) {
        return new Scope(fields, null, outer, null, 0);
    }

    static Scope empty(Scope outer) {
        return of(List.of(), outer);
    }

    public Scope with(List<Object> row) {
        return new Scope(this.fields, row, this.outer, null, this.rowNumber);
    }

    Scope within(Scope outer) {
        return new Scope(this.fields, this.row, outer, this.group, this.rowNumber);
    }

    Scope withGroup(List<List<Object>> group) {
        return new Scope(this.fields, group.isEmpty() ? null : group.getFirst(), this.outer, group, this.rowNumber);
    }

    Scope numbered(long rowNumber) {
        return new Scope(this.fields, this.row, this.outer, this.group, rowNumber);
    }

    Position resolve(Expression.Column column) {
        var matches = IntStream.range(0, this.fields.size()).filter(index -> this.fields.get(index).answersTo(column)).boxed()
                .toList();
        if (matches.size() > 1) {
            throw Reason.AMBIGUOUS_COLUMN.of(column.name());
        }
        if (matches.size() == 1) {
            return new Position(this, matches.getFirst());
        }
        if (this.outer == null) {
            throw Reason.NO_SUCH_COLUMN_IN_QUESTION.of(asTyped(column));
        }
        return this.outer.resolve(column);
    }

    static String asTyped(Expression.Column column) {
        return column.qualifier() == null ? column.name() : column.qualifier() + "." + column.name();
    }
}
