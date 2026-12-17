package airhacks.zdb.query.entity;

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

    public Cursor(String name, String schema, Table table, List<Row> stored, List<List<Object>> rows) {
        this.name = name;
        this.schema = schema;
        this.table = table;
        this.stored = stored;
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
        return isOnRow() ? Optional.of(this.rows.get(this.position)) : Optional.empty();
    }

    public boolean isOnRow() {
        return this.position > BEFORE_FIRST && this.position < this.rows.size();
    }

    /// The stored row the cursor is on; empty before the first row and after the last one.
    public Optional<Row> current() {
        return isOnRow() ? Optional.of(this.stored.get(this.position)) : Optional.empty();
    }
}
