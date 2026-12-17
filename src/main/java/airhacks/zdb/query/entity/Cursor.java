package airhacks.zdb.query.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import airhacks.zdb.rows.entity.Row;
import airhacks.zdb.schema.entity.Table;

/// A named place in the answer of a question that marked its rows for a later change.
/// It starts before the first row and moves one row at a time; the stored row it is on can then be changed or removed.
public class Cursor {

    static final int BEFORE_FIRST = -1;

    String name;
    String schema;
    Table table;
    List<Row> stored;
    List<List<Object>> rows;
    int position = BEFORE_FIRST;
    boolean currentRemoved;

    public Cursor(String name, String schema, Table table, List<Row> stored, List<List<Object>> rows) {
        this.name = name;
        this.schema = schema;
        this.table = table;
        this.stored = new ArrayList<>(stored);
        this.rows = rows;
    }

    public String name() {
        return this.name;
    }

    public String schema() {
        return this.schema;
    }

    public Table table() {
        return this.table;
    }

    /// Moves to the next row and gives it; empty when there are no more rows.
    public Optional<List<Object>> step() {
        if (this.position < this.rows.size()) {
            this.position++;
        }
        this.currentRemoved = false;
        return isOnRow() ? Optional.of(this.rows.get(this.position)) : Optional.empty();
    }

    public boolean isOnRow() {
        return this.position > BEFORE_FIRST && this.position < this.rows.size();
    }

    /// The stored row the cursor is on; empty before the first row and after the last one.
    public Optional<Row> current() {
        return isOnRow() && !this.currentRemoved ? Optional.of(this.stored.get(this.position)) : Optional.empty();
    }

    /// Follows a change of the stored row the cursor is on.
    public void currentChangedTo(Row changed) {
        this.stored.set(this.position, changed);
    }

    /// After the removal of its stored row the cursor is on no row until it moves.
    public void currentRemoved() {
        this.currentRemoved = true;
    }
}
