package airhacks.zdb.sessions.control;

import static airhacks.zdb.sessions.Requirement.Rn.*;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.ToLongFunction;
import airhacks.zdb.query.control.OpenCursors;
import airhacks.zdb.query.control.StatedQuestions;
import airhacks.zdb.recovery.control.RunningDatabase;
import airhacks.zdb.rows.control.StatedChanges;
import airhacks.zdb.schema.control.Rejection.Reason;
import airhacks.zdb.schema.control.StatedDefinitions;
import airhacks.zdb.sessions.Requirement;
import airhacks.zdb.sessions.entity.Session;
import airhacks.zdb.sessions.entity.StatementEvent;
import airhacks.zdb.sessions.entity.StatementTextEvent;
import airhacks.zdb.transactions.control.StatedWork;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// A session of the application on a running database. It finds the capability a statement belongs to by its first words,
/// hands the statement over, and brings every answer and every rejection into one shape.
/// Its requests run one after the other.
public class OpenSession {

    static final char STATEMENT_END = ';';
    static final char QUOTE = '\'';

    RunningDatabase running;
    Session session = new Session();
    airhacks.zdb.transactions.control.Session work;
    StatedDefinitions definitions;
    StatedChanges changes;
    StatedQuestions questions;
    StatedWork statedWork;

    OpenSession(RunningDatabase running) {
        var cursors = new OpenCursors();
        this.running = running;
        this.work = new airhacks.zdb.transactions.control.Session(running.work());
        this.definitions = new StatedDefinitions(running.definitions());
        this.changes = new StatedChanges(running.definitions(), running.storedRows(), cursors);
        this.questions = new StatedQuestions(this.work, running.definitions(), running.storedRows(), cursors);
        this.statedWork = new StatedWork(this.work, running.definitions());
    }

    @Requirement({ R1_1, R1_2, R1_3, R1_4, R1_5, R1_6, R1_7 })
    public static OpenSession on(RunningDatabase running) {
        if (!running.database().isRunning()) {
            throw Rejection.of(Reason.DATABASE_NOT_RUNNING.of(running.database()));
        }
        return new OpenSession(running);
    }

    public Session session() {
        return this.session;
    }

    @Requirement({ R2_1, R2_2, R2_3 })
    public synchronized void chooseConfirmation(boolean on) {
        request(() -> this.work.chooseConfirmation(on));
    }

    @Requirement({ R3_1, R3_9, R3_10, R6_5, R6_6, R6_7 })
    public synchronized Answer run(String statement, Object... values) {
        return recorded(statement, () -> answer(statement, values), Answer::affectedRows);
    }

    @Requirement({ R7_1, R7_5 })
    public synchronized void openCursor(String name, String question, Object... values) {
        recorded(question, () -> done(() -> this.questions.openCursor(name, question, values)), _ -> 0);
    }

    /// The next row of the cursor; empty when the cursor has no more rows.
    @Requirement({ R7_2, R7_3, R7_5 })
    public synchronized Optional<List<Object>> stepCursor(String name) {
        return request(() -> this.questions.stepCursor(name));
    }

    @Requirement({ R7_4, R7_5 })
    public synchronized void closeCursor(String name) {
        request(() -> this.questions.closeCursor(name));
    }

    /// The end of the unit of work ends the cursors of the session with it.
    @Requirement({ R8_1, R8_2, R8_3, R8_4, R8_5 })
    public synchronized void close() {
        if (!this.session.isOpen()) {
            return;
        }
        this.work.end();
        this.definitions.forgetTemporaryTables();
        this.session.close();
    }

    /// The events end before their fields are filled, so their duration is the duration of the statement.
    @Requirement({ R9_1, R9_2, R9_3, R9_4, R9_5, R10_1, R10_2, R10_3, R10_4, R10_5 })
    <T> T recorded(String statement, Supplier<T> request, ToLongFunction<T> rows) {
        var event = new StatementEvent();
        var text = new StatementTextEvent();
        event.begin();
        text.begin();
        try {
            var answer = request(request);
            event.succeeded(rows.applyAsLong(answer));
            return answer;
        } catch (Rejection rejection) {
            event.rejected(rejection.sqlState());
            throw rejection;
        } finally {
            event.end();
            text.end();
            if (event.shouldCommit() || text.shouldCommit()) {
                event.describe(this.running.database().toString(), statement);
                text.describe(event, statement);
                event.commit();
                text.commit();
            }
        }
    }

    void request(Runnable request) {
        request(() -> done(request));
    }

    static Void done(Runnable request) {
        request.run();
        return null;
    }

    /// Every request of an open session on a running database ends in an answer or in the one rejection of a session.
    @Requirement({ R6_5, R8_6, R8_7, R8_8 })
    <T> T request(Supplier<T> request) {
        try {
            requireOpen();
            return request.get();
        } catch (airhacks.zdb.schema.control.Rejection rejection) {
            throw Rejection.of(rejection);
        } catch (airhacks.zdb.transactions.control.Rejection rejection) {
            throw Rejection.of(rejection);
        }
    }

    void requireOpen() {
        if (!this.session.isOpen() || !this.running.database().isRunning()) {
            throw airhacks.zdb.transactions.control.Rejection.Reason.NO_CONNECTION.of();
        }
    }

    @Requirement({ R3_2, R3_3, R3_4, R3_5, R3_6, R3_7, R3_8, R4_2, R4_6, R6_1, R6_2, R6_3 })
    Answer answer(String statement, Object... values) {
        var words = words(statement);
        return switch (words.getFirst()) {
            case "SELECT", "VALUES", "(" -> Answer.ofQuestion(this.questions.askQuestion(statement, values));
            case "INSERT" -> Answer.ofChange(this.work.ask(unit -> this.changes.addRows(unit, statement, values)));
            case "UPDATE" -> Answer.ofChange(this.work.ask(unit -> namesCursor(words)
                    ? this.changes.changeCurrentRow(unit, statement, values) : this.changes.changeRows(unit, statement, values)));
            case "DELETE" -> Answer.ofChange(this.work.ask(unit -> namesCursor(words)
                    ? this.changes.removeCurrentRow(unit, statement, values) : this.changes.removeRows(unit, statement, values)));
            case "TRUNCATE" -> Answer.ofChange(this.work.ask(unit -> this.changes.emptyTable(unit, statement, values)));
            default -> withoutValues(words, statement, values);
        };
    }

    /// The words of the one statement in the text, in upper case; a question in parentheses starts with "(".
    static List<String> words(String text) {
        var statement = text.strip();
        if (statement.isEmpty() || holdsSecondStatement(statement)) {
            throw airhacks.zdb.transactions.control.Rejection.Reason.SYNTAX.of(statement);
        }
        if (statement.startsWith("(")) {
            return List.of("(");
        }
        return List.of(statement.toUpperCase(Locale.ROOT).replace("=", " = ").split("\\s+"));
    }

    /// As Derby, a session takes no end mark of a statement, so it takes no second statement behind one.
    static boolean holdsSecondStatement(String statement) {
        var quoted = false;
        for (var character : statement.toCharArray()) {
            quoted = character == QUOTE ? !quoted : quoted;
            if (character == STATEMENT_END && !quoted) {
                return true;
            }
        }
        return false;
    }

    static boolean namesCursor(List<String> words) {
        var where = words.lastIndexOf("WHERE");
        return where >= 0 && words.subList(where, words.size()).stream().limit(3).toList().equals(List.of("WHERE", "CURRENT", "OF"));
    }

    /// Only questions and changes of rows take values; any other statement has no `?` mark to take one.
    @Requirement({ R6_4, R4_1, R4_3, R4_4, R4_5, R4_7, R5_1, R5_2 })
    Answer withoutValues(List<String> words, String statement, Object... values) {
        if (values.length > 0) {
            throw Reason.PARAMETER_OUT_OF_RANGE.of(1, 0);
        }
        switch (words.getFirst()) {
            case "CREATE", "ALTER", "RENAME", "DROP" -> this.work.run(unit -> define(unit, second(words), statement));
            case "DECLARE" -> this.definitions.declareTemporaryTable(statement);
            case "SET" -> set(words, statement);
            case "COMMIT" -> this.statedWork.confirmWork(statement);
            case "ROLLBACK" -> undo(words, statement);
            case "SAVEPOINT" -> this.statedWork.setSavepoint(statement);
            case "RELEASE" -> this.statedWork.releaseSavepoint(statement);
            case "LOCK" -> this.statedWork.lockTable(statement);
            default -> throw airhacks.zdb.transactions.control.Rejection.Reason.SYNTAX.of(statement.strip());
        }
        return Answer.nothing();
    }

    static String second(List<String> words) {
        return words.size() > 1 ? words.get(1) : "";
    }

    void define(UnitOfWork unit, String what, String statement) {
        var first = words(statement).getFirst();
        statementFor(first, what, statement).accept(unit);
    }

    Consumer<UnitOfWork> statementFor(String first, String what, String statement) {
        return switch (first + " " + what) {
            case "CREATE SCHEMA" -> unit -> this.definitions.defineSchema(unit, statement);
            case "CREATE TABLE" -> unit -> this.definitions.defineTable(unit, statement);
            case "CREATE INDEX", "CREATE UNIQUE" -> unit -> this.definitions.defineIndex(unit, statement);
            case "CREATE VIEW" -> unit -> this.definitions.defineView(unit, statement);
            case "CREATE SEQUENCE" -> unit -> this.definitions.defineSequence(unit, statement);
            case "CREATE SYNONYM" -> unit -> this.definitions.defineSynonym(unit, statement);
            case "ALTER TABLE" -> unit -> this.definitions.changeTable(unit, statement);
            case "RENAME TABLE" -> unit -> this.definitions.renameTable(unit, statement);
            case "RENAME COLUMN" -> unit -> this.definitions.renameColumn(unit, statement);
            case "RENAME INDEX" -> unit -> this.definitions.renameIndex(unit, statement);
            case "DROP SCHEMA" -> unit -> this.definitions.removeSchema(unit, statement);
            case "DROP TABLE" -> unit -> this.definitions.removeTable(unit, statement);
            case "DROP INDEX" -> unit -> this.definitions.removeIndex(unit, statement);
            case "DROP VIEW" -> unit -> this.definitions.removeView(unit, statement);
            case "DROP SEQUENCE" -> unit -> this.definitions.removeSequence(unit, statement);
            case "DROP SYNONYM" -> unit -> this.definitions.removeSynonym(unit, statement);
            default -> throw airhacks.zdb.transactions.control.Rejection.Reason.SYNTAX.of(statement.strip());
        };
    }

    void set(List<String> words, String statement) {
        if (words.subList(1, Math.min(3, words.size())).contains("ISOLATION")) {
            this.statedWork.chooseIsolation(statement);
            return;
        }
        this.definitions.switchSchema(statement);
        switchTo(this.definitions.currentSchema());
    }

    /// One current schema for every kind of statement of the session.
    void switchTo(String schema) {
        this.session.switchTo(schema);
        this.changes.inSchema(schema);
        this.questions.inSchema(schema);
        this.statedWork.inSchema(schema);
    }

    void undo(List<String> words, String statement) {
        if (words.contains("SAVEPOINT")) {
            this.statedWork.undoToSavepoint(statement);
            return;
        }
        this.statedWork.undoWork(statement);
    }
}
