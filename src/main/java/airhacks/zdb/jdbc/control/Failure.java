package airhacks.zdb.jdbc.control;

import java.sql.SQLDataException;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.SQLNonTransientConnectionException;
import java.sql.SQLSyntaxErrorException;
import java.sql.SQLTransactionRollbackException;
import java.sql.SQLWarning;
import java.text.MessageFormat;
import airhacks.zdb.sessions.control.Rejection;

/// The errors and notes of a connection, with Derby's SQL state and text where Derby has one.
/// An error of another capability keeps its SQL state and text.
public enum Failure {
    DATABASE_NOT_FOUND("XJ004", "Database ''{0}'' not found."),
    DATABASE_NOT_CREATED("XJ041", "Failed to create database ''{0}'', see the next exception for details."),
    EXISTING_DATABASE("01J01", "Database ''{0}'' not created, connection made to existing database instead."),
    NO_CONNECTION("08003", "No current connection."),
    NOT_SUPPORTED("0A000", "Feature not implemented: {0}."),
    STATEMENT_CLOSED("XJ012", "''{0}'' already closed."),
    ROWS_CLOSED("XCL16", "ResultSet not open. Operation ''{0}'' not permitted. Verify that autocommit is off."),
    NO_CURRENT_ROW("24000", "Invalid cursor state - no current row."),
    NO_SUCH_COLUMN("S0022", "Column ''{0}'' not found."),
    COLUMN_OUT_OF_RANGE("XCL14", "The column position ''{0}'' is out of range.  The number of columns for this ResultSet is ''{1}''."),
    NOT_A_QUESTION("X0Y78", "Statement.executeQuery() cannot be called with a statement that returns a row count."),
    QUESTION_NOT_ALLOWED("X0Y79", "Statement.executeUpdate() cannot be called with a statement that returns a ResultSet."),
    PARAMETER_WITHOUT_VALUE("07000", "At least one parameter to the current statement is uninitialized."),
    NOT_CONVERTIBLE("22005", "An attempt was made to get a data value of type ''{0}'' from a data value of type ''{1}''."),
    EMPTY_BATCH("ZDB05", "A batch needs at least one entry.");

    String sqlState;
    String text;

    Failure(String sqlState, String text) {
        this.sqlState = sqlState;
        this.text = text;
    }

    public String sqlState() {
        return this.sqlState;
    }

    public SQLException of(Object... arguments) {
        return withState(this.sqlState, MessageFormat.format(this.text, arguments), null);
    }

    public SQLWarning note(Object... arguments) {
        return new SQLWarning(MessageFormat.format(this.text, arguments), this.sqlState);
    }

    /// What the application gets for anything that ends a request: the errors of the platform stay as they are.
    public static Throwable from(Throwable cause) {
        return switch (cause) {
            case Rejection rejection -> withState(rejection.sqlState(), rejection.getMessage(), rejection);
            case airhacks.zdb.schema.control.Rejection rejection -> withState(rejection.sqlState(), rejection.getMessage(), rejection);
            default -> cause;
        };
    }

    public static SQLException rejected(RuntimeException cause) {
        return from(cause) instanceof SQLException error ? error : new SQLException(cause);
    }

    /// The kind of error that the platform assigns to the class of the SQL state, as Derby does.
    static SQLException withState(String sqlState, String text, Throwable cause) {
        return switch (sqlState.substring(0, 2)) {
            case "0A" -> new SQLFeatureNotSupportedException(text, sqlState, cause);
            case "08" -> new SQLNonTransientConnectionException(text, sqlState, cause);
            case "22" -> new SQLDataException(text, sqlState, cause);
            case "23" -> new SQLIntegrityConstraintViolationException(text, sqlState, cause);
            case "40" -> new SQLTransactionRollbackException(text, sqlState, cause);
            case "42" -> new SQLSyntaxErrorException(text, sqlState, cause);
            default -> new SQLException(text, sqlState, cause);
        };
    }
}
