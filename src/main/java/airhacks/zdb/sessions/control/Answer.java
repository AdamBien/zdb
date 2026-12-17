package airhacks.zdb.sessions.control;

import java.util.List;
import airhacks.zdb.rows.control.Outcome;
import airhacks.zdb.rows.control.Outcome.Note;

/// What a session answers for one statement, whatever the statement:
/// rows with their column names for a question, the number of rows for a change of rows, neither for any other statement,
/// and in every case the notes that Derby gives.
public record Answer(Holds holds, List<String> columnNames, List<List<Object>> rows, long rowCount, List<Note> notes) {

    public enum Holds {
        ROWS, ROW_COUNT, NOTHING
    }

    static Answer ofQuestion(airhacks.zdb.query.control.Answer answer) {
        return new Answer(Holds.ROWS, answer.names(), answer.rows(), 0, List.of());
    }

    static Answer ofChange(Outcome outcome) {
        return new Answer(Holds.ROW_COUNT, List.of(), List.of(), outcome.rows(), outcome.notes());
    }

    static Answer nothing() {
        return new Answer(Holds.NOTHING, List.of(), List.of(), 0, List.of());
    }

    public boolean hasRows() {
        return this.holds == Holds.ROWS;
    }

    public boolean hasRowCount() {
        return this.holds == Holds.ROW_COUNT;
    }
}
