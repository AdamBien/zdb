package airhacks.zdb.jdbc.boundary;

import static airhacks.zdb.jdbc.Requirement.Rn.*;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLWarning;
import java.sql.Savepoint;
import java.sql.Statement;
import airhacks.zdb.jdbc.Requirement;
import airhacks.zdb.jdbc.control.Address;
import airhacks.zdb.jdbc.control.Calls;
import airhacks.zdb.jdbc.control.Failure;
import airhacks.zdb.jdbc.control.StartedDatabases;
import airhacks.zdb.jdbc.entity.Connection;
import airhacks.zdb.recovery.control.RunningDatabase;
import airhacks.zdb.sessions.control.Answer;
import airhacks.zdb.sessions.control.OpenSession;
import airhacks.zdb.sessions.control.Rejection;

/// What the platform's connection asks of zdb: one session on the database that its address names.
/// Each public method answers the call of the same name of the platform's interface.
public class OpenConnection {

    static final String SET_SAVEPOINT = "SAVEPOINT %s ON ROLLBACK RETAIN CURSORS";
    static final String UNDO_TO_SAVEPOINT = "ROLLBACK TO SAVEPOINT %s";
    static final String RELEASE_SAVEPOINT = "RELEASE SAVEPOINT %s";
    static final String SET_SCHEMA = "SET SCHEMA %s";
    static final String SET_ISOLATION = "SET ISOLATION %s";

    /// The isolation levels of the platform under the names that Derby's SQL gives them.
    enum Isolation {
        UR(java.sql.Connection.TRANSACTION_READ_UNCOMMITTED),
        CS(java.sql.Connection.TRANSACTION_READ_COMMITTED),
        RS(java.sql.Connection.TRANSACTION_REPEATABLE_READ),
        RR(java.sql.Connection.TRANSACTION_SERIALIZABLE);

        int level;

        Isolation(int level) {
            this.level = level;
        }

        static Isolation of(int level) throws SQLException {
            return java.util.stream.Stream.of(values()).filter(isolation -> isolation.level == level).findFirst()
                    .orElseThrow(() -> Failure.NOT_SUPPORTED.of("isolation level " + level));
        }
    }

    Connection connection;
    Address address;
    RunningDatabase running;
    OpenSession session;
    java.sql.Connection exposed;
    int savepoints;

    OpenConnection(Address address, RunningDatabase running) {
        this.connection = new Connection(address.text());
        this.address = address;
        this.running = running;
        this.session = OpenSession.on(running);
        this.exposed = Calls.as(java.sql.Connection.class, this);
    }

    @Requirement({ R1_1, R1_2, R1_3, R1_4, R1_5, R1_6, R1_7, R1_8, R1_9, R1_10, R1_11 })
    static java.sql.Connection to(Address address) throws SQLException {
        try {
            var found = StartedDatabases.find(address);
            var open = new OpenConnection(address, found.running());
            if (address.create() && found.existed()) {
                open.connection.note(Failure.EXISTING_DATABASE.note(address.database()));
            }
            return open.exposed;
        } catch (Rejection | airhacks.zdb.schema.control.Rejection rejection) {
            throw Failure.rejected(rejection);
        }
    }

    @Requirement({ R10_4, R10_5, R10_6 })
    void requireOpen() throws SQLException {
        if (!this.connection.isOpen() || !this.running.database().isRunning()) {
            throw Failure.NO_CONNECTION.of();
        }
    }

    Answer run(String statement, Object... values) throws SQLException {
        requireOpen();
        return this.session.run(statement, values);
    }

    public Statement createStatement() throws SQLException {
        requireOpen();
        return new SentStatement(this, null).exposed;
    }

    /// Rows are read forward and never changed through their answer; a statement that asks for more is not supported.
    public Statement createStatement(int type, int concurrency) throws SQLException {
        requireForwardRows(type, concurrency);
        return createStatement();
    }

    public PreparedStatement prepareStatement(String statement) throws SQLException {
        requireOpen();
        return (PreparedStatement) new SentStatement(this, statement).exposed;
    }

    public PreparedStatement prepareStatement(String statement, int type, int concurrency) throws SQLException {
        requireForwardRows(type, concurrency);
        return prepareStatement(statement);
    }

    static void requireForwardRows(int type, int concurrency) throws SQLException {
        if (type != ResultSet.TYPE_FORWARD_ONLY || concurrency != ResultSet.CONCUR_READ_ONLY) {
            throw Failure.NOT_SUPPORTED.of("rows that step backwards or change through their answer");
        }
    }

    @Requirement(R3_1)
    public void setAutoCommit(boolean statementConfirmation) throws SQLException {
        requireOpen();
        this.session.chooseConfirmation(statementConfirmation);
        this.connection.confirmEveryStatement(statementConfirmation);
    }

    public boolean getAutoCommit() throws SQLException {
        requireOpen();
        return this.connection.confirmsEveryStatement();
    }

    @Requirement(R7_1)
    public void commit() throws SQLException {
        run("COMMIT");
    }

    @Requirement(R7_2)
    public void rollback() throws SQLException {
        run("ROLLBACK");
    }

    @Requirement({ R8_1, R8_4 })
    public Savepoint setSavepoint() throws SQLException {
        return set(MarkedSavepoint.numbered(++this.savepoints));
    }

    @Requirement({ R8_1, R8_4 })
    public Savepoint setSavepoint(String name) throws SQLException {
        return set(MarkedSavepoint.named(name));
    }

    Savepoint set(MarkedSavepoint savepoint) throws SQLException {
        run(SET_SAVEPOINT.formatted(savepoint.name()));
        return savepoint;
    }

    @Requirement({ R8_2, R8_4 })
    public void releaseSavepoint(Savepoint savepoint) throws SQLException {
        run(RELEASE_SAVEPOINT.formatted(savepoint.getSavepointName()));
    }

    @Requirement({ R8_3, R8_4 })
    public void rollback(Savepoint savepoint) throws SQLException {
        run(UNDO_TO_SAVEPOINT.formatted(savepoint.getSavepointName()));
    }

    @Requirement({ R9_1, R9_2, R9_3 })
    public DatabaseMetaData getMetaData() throws SQLException {
        requireOpen();
        return Calls.as(DatabaseMetaData.class, new Description(this));
    }

    @Requirement({ R10_1, R10_2, R10_3, R10_7 })
    public void close() {
        if (!this.connection.isOpen()) {
            return;
        }
        this.session.close();
        this.connection.close();
    }

    public boolean isClosed() {
        return !this.connection.isOpen() || !this.running.database().isRunning();
    }

    public boolean isValid(int timeoutInSeconds) {
        return !isClosed();
    }

    public SQLWarning getWarnings() throws SQLException {
        requireOpen();
        return this.connection.notes().orElse(null);
    }

    public void clearWarnings() throws SQLException {
        requireOpen();
        this.connection.forgetNotes();
    }

    public String getSchema() throws SQLException {
        requireOpen();
        return this.session.session().currentSchema();
    }

    public void setSchema(String schema) throws SQLException {
        run(SET_SCHEMA.formatted(schema));
    }

    /// zdb has no catalogs.
    public String getCatalog() throws SQLException {
        requireOpen();
        return null;
    }

    public void setTransactionIsolation(int level) throws SQLException {
        run(SET_ISOLATION.formatted(Isolation.of(level)));
    }

    public int getTransactionIsolation() throws SQLException {
        requireOpen();
        return Isolation.CS.level;
    }

    public boolean isReadOnly() throws SQLException {
        requireOpen();
        return false;
    }

    public void setReadOnly(boolean readOnly) throws SQLException {
        requireOpen();
        if (readOnly) {
            throw Failure.NOT_SUPPORTED.of("a connection that only reads");
        }
    }

    @Override
    public String toString() {
        return this.connection.address();
    }
}
