package airhacks.zdb.query.control;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import airhacks.zdb.schema.control.Rejection.Reason;
import airhacks.zdb.schema.entity.Column.Kind;

/// The columns a computed value can name, with the row they stand for.
/// A scope without a row only tells whether a name is valid and what kind of value it gives.
/// `outer` is the scope of the question around a question inside it; `group` holds the rows a total runs over.
/// `places` remembers where each named column is. The scopes of all rows share it, since the place is the same for every row.
public record Scope(List<Field> fields, List<Object> row, Scope outer, List<List<Object>> group, long rowNumber,
        Map<Expression.Column, Place> places) {

    public record Field(String qualifier, String name, Kind kind) {

        boolean answersTo(Expression.Column column) {
            return this.name.equals(column.name()) && (column.qualifier() == null || column.qualifier().equals(this.qualifier));
        }
    }

    /// The index of a column in the scope that lies `distance` questions further out.
    record Place(int distance, int index) {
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
        return new Scope(fields, null, outer, null, 0, new HashMap<>());
    }

    static Scope empty(Scope outer) {
        return of(List.of(), outer);
    }

    public Scope with(List<Object> row) {
        return new Scope(this.fields, row, this.outer, null, this.rowNumber, this.places);
    }

    /// Starts with no places, because a column can be elsewhere in another outer scope.
    Scope within(Scope outer) {
        return new Scope(this.fields, this.row, outer, this.group, this.rowNumber, new HashMap<>());
    }

    Scope withGroup(List<List<Object>> group) {
        return new Scope(this.fields, group.isEmpty() ? null : group.getFirst(), this.outer, group, this.rowNumber, this.places);
    }

    Scope numbered(long rowNumber) {
        return new Scope(this.fields, this.row, this.outer, this.group, rowNumber, this.places);
    }

    Position resolve(Expression.Column column) {
        var place = this.places.get(column);
        if (place == null) {
            place = place(column);
            this.places.put(column, place);
        }
        return new Position(outwards(place.distance()), place.index());
    }

    Scope outwards(int distance) {
        return distance == 0 ? this : this.outer.outwards(distance - 1);
    }

    Place place(Expression.Column column) {
        var matches = IntStream.range(0, this.fields.size()).filter(index -> this.fields.get(index).answersTo(column)).boxed()
                .toList();
        if (matches.size() > 1) {
            throw Reason.AMBIGUOUS_COLUMN.of(column.name());
        }
        if (matches.size() == 1) {
            return new Place(0, matches.getFirst());
        }
        if (this.outer == null) {
            throw Reason.NO_SUCH_COLUMN_IN_QUESTION.of(asTyped(column));
        }
        var further = this.outer.place(column);
        return new Place(further.distance() + 1, further.index());
    }

    static String asTyped(Expression.Column column) {
        return column.qualifier() == null ? column.name() : column.qualifier() + "." + column.name();
    }
}
