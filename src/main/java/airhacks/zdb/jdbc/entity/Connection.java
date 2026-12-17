package airhacks.zdb.jdbc.entity;

import java.sql.SQLWarning;
import java.util.Optional;

/// What the application holds for one connection address: open or closed,
/// with its choice of statement confirmation and the notes that it got so far.
public class Connection {

    String address;
    boolean open = true;
    boolean statementConfirmation = true;
    SQLWarning notes;

    public Connection(String address) {
        this.address = address;
    }

    public String address() {
        return this.address;
    }

    public boolean isOpen() {
        return this.open;
    }

    public void close() {
        this.open = false;
    }

    public boolean confirmsEveryStatement() {
        return this.statementConfirmation;
    }

    public void confirmEveryStatement(boolean choice) {
        this.statementConfirmation = choice;
    }

    public void note(SQLWarning note) {
        if (this.notes == null) {
            this.notes = note;
            return;
        }
        this.notes.setNextWarning(note);
    }

    public Optional<SQLWarning> notes() {
        return Optional.ofNullable(this.notes);
    }

    public void forgetNotes() {
        this.notes = null;
    }
}
