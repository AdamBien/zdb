package airhacks.zdb.rows.control;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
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

    /// The rows of every table that the unit of work changed and has not finished, by table id.
    public Map<String, List<Row>> changedBy(UnitOfWork unit) {
        if (unit == null || this.writer != unit) {
            return Map.of();
        }
        var earlier = this.confirmed;
        return this.current.entrySet().stream().filter(entry -> entry.getValue() != earlier.get(entry.getKey()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /// The confirmed rows of every table, by table id.
    public Map<String, List<Row>> confirmed() {
        return this.confirmed;
    }

    /// The number of confirmed rows held for any table, whether or not it still exists.
    public long confirmedRows() {
        return this.confirmed.values().stream().mapToLong(List::size).sum();
    }

    public synchronized Map<String, Long> lastNumbers() {
        return Map.copyOf(this.lastNumbers);
    }

    /// Puts back the rows and the automatic numbers that an earlier run of the application confirmed.
    public synchronized void restore(Map<String, List<Row>> rows, Map<String, Long> numbers) {
        this.confirmed = Map.copyOf(rows);
        this.current = this.confirmed;
        this.lastNumbers = new HashMap<>(numbers);
    }

    /// As in Derby, an undone unit of work does not give its automatic numbers back.
    public synchronized long nextNumber(Table table, Column column) {
        return this.lastNumbers.merge(table.id() + "." + column.name(), 1L, Long::sum);
    }
}
