package airhacks.zdb.rows.control;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import airhacks.zdb.rows.entity.Row;
import airhacks.zdb.schema.entity.Column;
import airhacks.zdb.schema.entity.Table;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// The rows of every table of one database. A change replaces the rows of a table as a whole,
/// so an earlier state stays valid for an undo and for the units of work that still read it.
public class StoredRows {

    volatile Map<String, List<Row>> confirmed = Map.of();
    Map<String, List<Row>> current = Map.of();
    volatile UnitOfWork writer;
    Map<String, Long> lastNumbers = new HashMap<>();

    /// The rows as a unit of work sees them: its own unfinished changes, and of other units of work only the confirmed ones.
    public List<Row> of(Table table, UnitOfWork viewer) {
        var visible = this.writer == viewer ? this.current : this.confirmed;
        return visible.getOrDefault(table.id(), List.of());
    }

    /// Keeps the new rows of the tables, by table id, in the unit of work.
    public void replace(UnitOfWork unit, Map<String, List<Row>> changed) {
        changing(unit);
        var next = new HashMap<>(this.current);
        next.putAll(changed);
        this.current = Map.copyOf(next);
    }

    void changing(UnitOfWork unit) {
        unit.reserveWriterRole();
        if (this.writer != unit) {
            this.writer = unit;
            unit.onEnd(this::publish);
        }
        var earlier = this.current;
        unit.onUndo(() -> this.current = earlier);
    }

    void publish() {
        this.confirmed = this.current;
        this.writer = null;
    }

    /// As in Derby, an undone unit of work does not give its automatic numbers back.
    public synchronized long nextNumber(Table table, Column column) {
        return this.lastNumbers.merge(table.id() + "." + column.name(), 1L, Long::sum);
    }
}
