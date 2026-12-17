package airhacks.zdb.transactions.boundary;

import static airhacks.zdb.transactions.Requirement.Rn.*;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.transactions.Requirement;
import airhacks.zdb.transactions.control.Rejection.Reason;
import airhacks.zdb.transactions.control.Session;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// The statements of one application session that start, structure and end its units of work.
public class TransactionStatements {

    static final String NAME = "([A-Z_][A-Z0-9_]*(?:\\.[A-Z_][A-Z0-9_]*)?)";
    static final Pattern CONFIRMATION = Pattern.compile("AUTOCOMMIT (ON|OFF)");
    static final Pattern SAVEPOINT = Pattern.compile("SAVEPOINT " + NAME + "((?: UNIQUE| ON ROLLBACK RETAIN LOCKS| ON ROLLBACK RETAIN CURSORS)+)");
    static final Pattern UNDO_TO_SAVEPOINT = Pattern.compile("ROLLBACK(?: WORK)? TO SAVEPOINT " + NAME);
    static final Pattern RELEASE_SAVEPOINT = Pattern.compile("RELEASE(?: TO)? SAVEPOINT " + NAME);
    static final Pattern LOCK_TABLE = Pattern.compile("LOCK TABLE " + NAME + " IN (SHARE|EXCLUSIVE) MODE");
    static final Pattern CONFIRM = Pattern.compile("COMMIT(?: WORK)?");
    static final Pattern UNDO = Pattern.compile("ROLLBACK(?: WORK)?");
    static final Pattern ISOLATION = Pattern.compile("SET(?: CURRENT)? ISOLATION(?: =)? (.+)");
    static final String MANDATORY_CLAUSE = "ON ROLLBACK RETAIN CURSORS";
    static final Set<String> READ_COMMITTED = Set.of("CS", "CURSOR STABILITY", "READ COMMITTED", "RESET");
    static final Set<String> OTHER_LEVELS = Set.of("RR", "RS", "UR", "REPEATABLE READ", "SERIALIZABLE", "DIRTY READ",
            "READ UNCOMMITTED");

    Session session;
    Definitions definitions;

    public TransactionStatements(Session session, Definitions definitions) {
        this.session = session;
        this.definitions = definitions;
    }

    static Matcher read(Pattern pattern, String statement) {
        var normalized = statement.strip().toUpperCase().replace("=", " = ").replaceAll("\\s+", " ");
        var matcher = pattern.matcher(normalized);
        if (!matcher.matches()) {
            throw Reason.SYNTAX.of(statement.strip());
        }
        return matcher;
    }

    @Requirement({ R2_3, R2_4, R2_5 })
    public void chooseConfirmation(String statement) {
        var choice = read(CONFIRMATION, statement).group(1);
        this.session.chooseConfirmation("ON".equals(choice));
    }

    @Requirement({ R5_1, R5_8 })
    public void setSavepoint(String statement) {
        var matcher = read(SAVEPOINT, statement);
        if (!matcher.group(2).contains(MANDATORY_CLAUSE)) {
            throw Reason.SYNTAX.of("MISSING " + MANDATORY_CLAUSE);
        }
        this.session.setSavepoint(matcher.group(1));
    }

    @Requirement({ R5_2, R5_3, R5_4, R5_7 })
    public void undoToSavepoint(String statement) {
        this.session.undoToSavepoint(read(UNDO_TO_SAVEPOINT, statement).group(1));
    }

    @Requirement({ R5_5, R5_7 })
    public void releaseSavepoint(String statement) {
        this.session.releaseSavepoint(read(RELEASE_SAVEPOINT, statement).group(1));
    }

    @Requirement({ R8_1, R8_2, R8_4 })
    public void lockTable(String statement) {
        var matcher = read(LOCK_TABLE, statement);
        var table = matcher.group(1);
        var exclusive = "EXCLUSIVE".equals(matcher.group(2));
        this.session.run(unit -> lock(unit, table, exclusive));
    }

    /// A share lock has no effect; the statement still belongs to the unit of work.
    void lock(UnitOfWork unit, String table, boolean exclusive) {
        requireTable(this.definitions.seenBy(unit), table);
        if (exclusive) {
            unit.lockTable(table);
        }
    }

    /// An unqualified name refers to the schema that Derby uses by default.
    static void requireTable(Definitions visible, String table) {
        var separator = table.indexOf('.');
        var schemaName = separator < 0 ? Definitions.DEFAULT_SCHEMA : table.substring(0, separator);
        var tableName = table.substring(separator + 1);
        var schema = visible.schemas().stream()
                .filter(candidate -> candidate.name().equals(schemaName))
                .findFirst()
                .orElseThrow(() -> Reason.NO_SUCH_SCHEMA.of(schemaName));
        if (!schema.tables().containsKey(tableName) && !schema.synonyms().containsKey(tableName)) {
            throw Reason.NO_SUCH_TABLE.of(table);
        }
    }

    @Requirement({ R3_1, R3_3, R3_6, R3_7, R5_6 })
    public void confirmWork(String statement) {
        read(CONFIRM, statement);
        this.session.confirm();
    }

    @Requirement({ R4_1, R4_2, R4_3, R5_6 })
    public void undoWork(String statement) {
        read(UNDO, statement);
        this.session.undo();
    }

    @Requirement({ R9_1, R9_2 })
    public void chooseIsolation(String statement) {
        var level = read(ISOLATION, statement).group(1);
        if (READ_COMMITTED.contains(level)) {
            return;
        }
        if (OTHER_LEVELS.contains(level)) {
            throw Reason.NOT_IMPLEMENTED.of("isolation level " + level);
        }
        throw Reason.SYNTAX.of(statement.strip());
    }
}
