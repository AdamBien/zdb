package airhacks.zdb.sessions.entity;

/// What the application holds between two statements: an open or closed session with its current schema.
public class Session {

    public static final String FIRST_SCHEMA = "APP";

    String currentSchema = FIRST_SCHEMA;
    boolean open = true;

    public String currentSchema() {
        return this.currentSchema;
    }

    public void switchTo(String schema) {
        this.currentSchema = schema;
    }

    public boolean isOpen() {
        return this.open;
    }

    public void close() {
        this.open = false;
    }
}
