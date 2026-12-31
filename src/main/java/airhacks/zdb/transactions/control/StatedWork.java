package airhacks.zdb.transactions.control;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.transactions.control.Rejection.Reason;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// What the statements of one application session state about its units of work: each is read and carried out here.
public class StatedWork {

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
    String currentSchema = Definitions.DEFAULT_SCHEMA;

    public StatedWork(Session session, Definitions definitions) {
        this.session = session;
        this.definitions = definitions;
    }

    static Matcher read(Pattern pattern, String statement) {
        var normalized = statement.strip().toUpperCase(Locale.ROOT).replace("=", " = ").replaceAll("\\s+", " ");
        var matcher = pattern.matcher(normalized);
        if (!matcher.matches()) {
            throw Reason.SYNTAX.of(statement.strip());
        }
        return matcher;
    }

    /// From now on an unqualified table name refers to this schema.
    public void inSchema(String currentSchema) {
        this.currentSchema = currentSchema;
    }

    public void chooseConfirmation(String statement) {
        var choice = read(CONFIRMATION, statement).group(1);
        this.session.chooseConfirmation("ON".equals(choice));
    }

    public void setSavepoint(String statement) {
        var matcher = read(SAVEPOINT, statement);
        if (!matcher.group(2).contains(MANDATORY_CLAUSE)) {
            throw Reason.SYNTAX.of("MISSING " + MANDATORY_CLAUSE);
        }
        this.session.setSavepoint(matcher.group(1));
    }

    public void undoToSavepoint(String statement) {
        this.session.undoToSavepoint(read(UNDO_TO_SAVEPOINT, statement).group(1));
    }

    public void releaseSavepoint(String statement) {
        this.session.releaseSavepoint(read(RELEASE_SAVEPOINT, statement).group(1));
    }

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

    /// An unqualified name refers to the current schema of the session; that is the schema Derby uses by default until the session chooses another.
    void requireTable(Definitions visible, String table) {
        var separator = table.indexOf('.');
        var schemaName = separator < 0 ? this.currentSchema : table.substring(0, separator);
        var tableName = table.substring(separator + 1);
        var schema = visible.schemas().stream()
                .filter(candidate -> candidate.name().equals(schemaName))
                .findFirst()
                .orElseThrow(() -> Reason.NO_SUCH_SCHEMA.of(schemaName));
        if (!schema.tables().containsKey(tableName) && !schema.synonyms().containsKey(tableName)) {
            throw Reason.NO_SUCH_TABLE.of(table);
        }
    }

    public void confirmWork(String statement) {
        read(CONFIRM, statement);
        this.session.confirm();
    }

    public void undoWork(String statement) {
        read(UNDO, statement);
        this.session.undo();
    }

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
