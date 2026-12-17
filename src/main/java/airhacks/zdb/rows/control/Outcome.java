package airhacks.zdb.rows.control;

import java.util.List;
import airhacks.zdb.schema.control.Rejection.Reason;

/// What a statement answers: the number of rows it added, changed or removed, and the notes that Derby gives with it.
public record Outcome(long rows, List<Note> notes) {

    public record Note(String sqlState, String text) {
    }

    /// As Derby, a statement that finds no row succeeds with a note.
    static Outcome of(long rows) {
        return new Outcome(rows, rows == 0 ? List.of(noRowFound()) : List.of());
    }

    static Outcome withoutNote(long rows) {
        return new Outcome(rows, List.of());
    }

    static Note noRowFound() {
        var note = Reason.NO_ROW_FOUND.of();
        return new Note(note.sqlState(), note.getMessage());
    }
}
