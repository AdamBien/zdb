package airhacks.zdb.sessions.control;

import java.util.List;
import airhacks.zdb.rows.control.Outcome;
import airhacks.zdb.rows.control.Outcome.Note;
import airhacks.zdb.schema.entity.Column.Kind;

/// What a session answers for one statement, whatever the statement:
/// rows with the name and the kind of value of each column for a question, the number of rows for a change of rows, neither for any other statement,
/// and in every case the notes that Derby gives.
public record Answer(Holds holds, List<String> columnNames, List<Kind> columnKinds, List<List<Object>> rows, long rowCount,
        List<Note> notes) {

    public enum Holds {
        ROWS, ROW_COUNT, NOTHING
    }

    static Answer ofQuestion(airhacks.zdb.query.control.Answer answer) {
        return new Answer(Holds.ROWS, answer.names(), answer.kinds(), answer.rows(), 0, List.of());
    }

    static Answer ofChange(Outcome outcome) {
        return new Answer(Holds.ROW_COUNT, List.of(), List.of(), List.of(), outcome.rows(), outcome.notes());
    }

    static Answer nothing() {
        return new Answer(Holds.NOTHING, List.of(), List.of(), List.of(), 0, List.of());
    }

    /// The rows of a question, or the rows that a change added, changed or removed.
    long affectedRows() {
        return hasRows() ? this.rows.size() : this.rowCount;
    }

    public boolean hasRows() {
        return this.holds == Holds.ROWS;
    }

    public boolean hasRowCount() {
        return this.holds == Holds.ROW_COUNT;
    }
}
