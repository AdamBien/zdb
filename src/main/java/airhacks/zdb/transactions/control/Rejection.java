package airhacks.zdb.transactions.control;

import java.text.MessageFormat;

public class Rejection extends RuntimeException {

    public enum Reason {
        SYNTAX("42X01", "Syntax error: {0}."),
        NOT_IMPLEMENTED("0A000", "Feature not implemented: {0}."),
        NO_SUCH_SAVEPOINT("3B001", "SAVEPOINT, {0} does not  exist or is not active in the current transaction."),
        SAVEPOINT_EXISTS("3B501", "A SAVEPOINT with the passed name already exists in the current transaction."),
        RESERVED_SAVEPOINT_NAME("42939", "An object cannot be created with the schema name ''{0}''."),
        NO_SUCH_SCHEMA("42Y07", "Schema ''{0}'' does not exist"),
        NO_SUCH_TABLE("42X05", "Table/View ''{0}'' does not exist."),
        NO_CONNECTION("08003", "No current connection."),
        LOCK_TIMEOUT("40XL1", "A lock could not be obtained within the time requested"),
        INVALID_PROPERTY_VALUE("XCY00", "Invalid value for property ''{0}''=''{1}''.");

        String sqlState;
        String text;

        Reason(String sqlState, String text) {
            this.sqlState = sqlState;
            this.text = text;
        }

        public Rejection of(Object... arguments) {
            return new Rejection(this, MessageFormat.format(this.text, arguments));
        }
    }

    Reason reason;

    Rejection(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason reason() {
        return this.reason;
    }

    public String sqlState() {
        return this.reason.sqlState;
    }

    @Override
    public String toString() {
        return "ERROR %s: %s".formatted(sqlState(), getMessage());
    }
}
