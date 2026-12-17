package airhacks.zdb.jdbc.boundary;

import java.sql.Savepoint;

/// A savepoint of a connection: the name the application gave it, or a number when it gave none.
public record MarkedSavepoint(int number, String name) implements Savepoint {

    static final String UNNAMED = "UNNAMED_";

    static MarkedSavepoint numbered(int number) {
        return new MarkedSavepoint(number, UNNAMED + number);
    }

    static MarkedSavepoint named(String name) {
        return new MarkedSavepoint(0, name);
    }

    @Override
    public int getSavepointId() {
        return this.number;
    }

    @Override
    public String getSavepointName() {
        return this.name;
    }
}
