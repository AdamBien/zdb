import static airhacks.zdb.sessions.Requirement.Rn.*;
import airhacks.zdb.recovery.boundary.Databases;
import airhacks.zdb.recovery.control.RunningDatabase;
import airhacks.zdb.sessions.Requirement.Rn;
import airhacks.zdb.sessions.boundary.Sessions;
import airhacks.zdb.sessions.control.Answer;
import airhacks.zdb.sessions.control.OpenSession;
import airhacks.zdb.sessions.control.Rejection;
import airhacks.zdb.sessions.entity.StatementEvent;
import airhacks.zdb.sessions.entity.StatementTextEvent;
import jdk.jfr.Event;
import jdk.jfr.Name;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;

static final String T = "CREATE TABLE T (ID INT NOT NULL PRIMARY KEY, NAME VARCHAR(10))";
static final String T_ROWS = "INSERT INTO T VALUES (1, 'a'), (2, 'b')";
static final String ALL = "SELECT ID, NAME FROM T ORDER BY ID";
static final String COUNT = "SELECT COUNT(*) FROM T";
static final String TWO_ROWS = "[[1, a], [2, b]]";
static final String NOTHING = "nothing";
static final String NO_CONNECTION = "08003";
static final String SYNTAX = "42X01";
static final String NO_TABLE = "42X05";
static final Duration STILL_WAITING = Duration.ofMillis(300);
static final AtomicInteger NAMES = new AtomicInteger();

/// What one case works with: a database without storage of its own name, and the check that names the statement.
record World(Rn req, Databases databases, RunningDatabase database, Map<String, OpenSession> sessions) {

    static World of(Rn req) {
        var databases = new Databases();
        return new World(req, databases, databases.startDatabase("sessions-" + NAMES.incrementAndGet()).running(), new HashMap<>());
    }

    OpenSession session(String name) {
        return sessions.computeIfAbsent(name, _ -> Sessions.openSession(database));
    }

    /// The answer of a statement of session A in one line, or the SQL state of its rejection.
    String a(String statement, Object... values) {
        return run("A", statement, values);
    }

    String b(String statement, Object... values) {
        return run("B", statement, values);
    }

    String run(String session, String statement, Object... values) {
        return outcome(() -> shown(Sessions.runStatement(session(session), statement, values)));
    }

    void unconfirmed(String session) {
        Sessions.chooseConfirmation(session(session), false);
    }

    /// A table T with two confirmed rows.
    void filled() {
        check(T, NOTHING, a(T));
        check(T_ROWS, "2 rows", a(T_ROWS));
    }

    void check(String subject, Object expected, Object actual) {
        assert expected.equals(actual) : "%s — %s — %s expected %s but was %s".formatted(req, req.statement(), subject, expected, actual);
    }
}

/// Rows for a question, the number of rows and the notes for a change, "nothing" for any other statement.
static String shown(Answer answer) {
    if (answer.hasRows()) {
        return String.valueOf(answer.rows());
    }
    if (!answer.hasRowCount()) {
        return NOTHING;
    }
    return Stream.concat(Stream.of(answer.rowCount() + " rows"), answer.notes().stream().map(note -> "note " + note.sqlState()))
            .collect(Collectors.joining(", "));
}

static String outcome(Supplier<String> request) {
    try {
        return request.get();
    } catch (Rejection rejection) {
        return rejection.sqlState();
    }
}

static String done(Runnable request) {
    return outcome(() -> ran(request));
}

static String ran(Runnable request) {
    request.run();
    return "done";
}

static String rejection(Runnable request) {
    try {
        request.run();
        return "no rejection";
    } catch (Rejection rejection) {
        return rejection.toString();
    }
}

static String step(World w, String session, String cursor) {
    return outcome(() -> Sessions.stepCursor(w.session(session), cursor).map(String::valueOf).orElse("no more rows"));
}

static boolean stillWaits(Future<String> answer) {
    try {
        answer.get(STILL_WAITING.toMillis(), TimeUnit.MILLISECONDS);
        return false;
    } catch (TimeoutException _) {
        return true;
    } catch (InterruptedException | ExecutionException failure) {
        throw new IllegalStateException(failure);
    }
}

static String ended(Future<String> answer) {
    try {
        return answer.get(5, TimeUnit.SECONDS);
    } catch (InterruptedException | ExecutionException | TimeoutException failure) {
        throw new IllegalStateException(failure);
    }
}

/// The events of one kind that the work leaves behind for one database, in the order of their start.
static List<RecordedEvent> recorded(Class<? extends Event> type, String database, Runnable work) {
    return recorded(type, database, work, recording -> recording.enable(type).withoutThreshold());
}

static List<RecordedEvent> recorded(Class<? extends Event> type, String database, Runnable work, Consumer<Recording> settings) {
    try (var recording = new Recording()) {
        settings.accept(recording);
        recording.start();
        work.run();
        recording.stop();
        var file = Files.createTempFile("zdb-events-", ".jfr");
        recording.dump(file);
        var events = RecordingFile.readAllEvents(file);
        Files.delete(file);
        return events.stream()
                .filter(event -> event.getEventType().getName().equals(type.getAnnotation(Name.class).value()))
                .filter(event -> database.equals(event.getString("database")))
                .sorted(Comparator.comparing(RecordedEvent::getStartTime))
                .toList();
    } catch (IOException failure) {
        throw new UncheckedIOException(failure);
    }
}

/// The named fields of each event, in one line per event.
static List<String> fields(List<RecordedEvent> events, String... names) {
    return events.stream()
            .map(event -> Stream.of(names).map(name -> String.valueOf(event.<Object>getValue(name))).collect(Collectors.joining(" ")))
            .map(String::strip)
            .toList();
}

record Case(Rn req, Consumer<World> scenario) {
}

static List<Case> cases() {
    return Stream.of(open(), confirmation(), statements(), otherCapabilities(), currentSchema(), rejected(), cursors(), close(), events(), textEvents())
            .flatMap(List::stream).toList();
}

static List<Case> open() {
    return List.of(
        new Case(R1_1, w -> {
            w.check("first statement of the session", NOTHING, w.a(T));
            w.check("question of the session", "[]", w.a(ALL));
        }),
        new Case(R1_2, w -> {
            w.session("A");
            w.check("open units of work", List.of(), w.database().work().open());
            w.check("writer role", Optional.empty(), w.database().work().writer());
        }),
        new Case(R1_3, w -> {
            w.filled();
            w.check("rows seen by another session without a confirmation", TWO_ROWS, w.b(ALL));
            w.check("undo after a confirmed statement", NOTHING, w.a("ROLLBACK"));
            w.check("rows after the undo", TWO_ROWS, w.a(ALL));
        }),
        new Case(R1_4, w -> {
            w.check("schema S", NOTHING, w.a("CREATE SCHEMA S"));
            w.check("table without a schema name", NOTHING, w.a("CREATE TABLE N (A INT)"));
            w.check("the table in APP", "[]", w.a("SELECT A FROM APP.N"));
            w.check("the table in S", NO_TABLE, w.a("SELECT A FROM S.N"));
            w.check("current schema", "APP", w.session("A").session().currentSchema());
        }),
        new Case(R1_5, w -> {
            w.databases().stopDatabase(w.database());
            w.check("SQL state", "ZDB04", outcome(() -> ran(() -> Sessions.openSession(w.database()))));
            w.check("error", "ERROR ZDB04: The database %s is not running.".formatted(w.database().database()),
                    rejection(() -> Sessions.openSession(w.database())));
        }),
        new Case(R1_6, w -> {
            w.filled();
            w.check("schema S", NOTHING, w.a("CREATE SCHEMA S"));
            w.check("table S.T", NOTHING, w.a("CREATE TABLE S.T (ID INT, NAME VARCHAR(10))"));
            w.unconfirmed("A");
            w.check("A switches its schema", NOTHING, w.a("SET SCHEMA S"));
            w.check("A declares a temporary table", NOTHING, w.a("DECLARE GLOBAL TEMPORARY TABLE W (A INT) NOT LOGGED"));
            w.check("B still asks in APP", TWO_ROWS, w.b(ALL));
            w.check("B still confirms every statement", "1 rows", w.b("INSERT INTO T VALUES (3, 'c')"));
            w.check("a third session sees the row of B", "[[3]]", w.run("C", COUNT));
            w.check("B declares the same temporary table", NOTHING, w.b("DECLARE GLOBAL TEMPORARY TABLE W (A INT) NOT LOGGED"));
            w.check("unconfirmed row of A in S.T", "1 rows", w.a("INSERT INTO T VALUES (9, 'z')"));
            w.check("A still sees its unconfirmed row in S", "[[9, z]]", w.a(ALL));
            w.check("B does not see it", "[]", w.b("SELECT ID FROM S.T"));
        }),
        new Case(R1_7, w -> {
            w.filled();
            var answers = IntStream.range(0, 200).mapToObj(number -> w.run("S" + number, COUNT)).distinct().toList();
            w.check("answers of 200 open sessions", List.of("[[2]]"), answers);
            w.check("open sessions", 201, w.sessions().size());
        }));
}

static List<Case> confirmation() {
    return List.of(
        new Case(R2_1, w -> {
            w.filled();
            w.unconfirmed("A");
            w.check("row", "1 rows", w.a("INSERT INTO T VALUES (3, 'c')"));
            w.check("second row", "1 rows", w.a("INSERT INTO T VALUES (4, 'd')"));
            w.check("B before the confirmation", "[[2]]", w.b(COUNT));
            w.check("confirmation", NOTHING, w.a("COMMIT"));
            w.check("B after the confirmation", "[[4]]", w.b(COUNT));
        }),
        new Case(R2_2, w -> {
            w.filled();
            w.unconfirmed("A");
            Sessions.chooseConfirmation(w.session("A"), true);
            w.check("row", "1 rows", w.a("INSERT INTO T VALUES (3, 'c')"));
            w.check("B without a confirmation by A", "[[3]]", w.b(COUNT));
        }),
        new Case(R2_3, w -> {
            w.filled();
            w.unconfirmed("A");
            w.check("row in an open unit of work", "1 rows", w.a("INSERT INTO T VALUES (3, 'c')"));
            w.check("B before the switch", "[[2]]", w.b(COUNT));
            Sessions.chooseConfirmation(w.session("A"), true);
            w.check("B after the switch: the open unit of work is confirmed", "[[3]]", w.b(COUNT));
        }));
}

static List<Case> statements() {
    return List.of(
        new Case(R3_1, w -> {
            w.filled();
            w.unconfirmed("A");
            w.check("change", "1 rows", w.a("UPDATE T SET NAME = 'x' WHERE ID = 1"));
            w.check("question in the same unit of work", "[[1, x], [2, b]]", w.a(ALL));
            w.check("writer role of the session", true, w.database().work().writer().isPresent());
            w.check("undo", NOTHING, w.a("ROLLBACK"));
            w.check("question after the undo", TWO_ROWS, w.a(ALL));
        }),
        new Case(R3_2, w -> {
            w.filled();
            var answer = Sessions.runStatement(w.session("A"), "SELECT ID, NAME AS N, ID * 2 AS TWICE FROM T ORDER BY ID DESC");
            w.check("has rows", true, answer.hasRows());
            w.check("has a number of rows", false, answer.hasRowCount());
            w.check("column names", List.of("ID", "N", "TWICE"), answer.columnNames());
            w.check("rows", "[[2, b, 4], [1, a, 2]]", String.valueOf(answer.rows()));
        }),
        new Case(R3_3, w -> {
            w.filled();
            var answer = Sessions.runStatement(w.session("A"), "SELECT ID, NAME FROM T WHERE ID > 5");
            w.check("has rows", true, answer.hasRows());
            w.check("column names", List.of("ID", "NAME"), answer.columnNames());
            w.check("rows", List.of(), answer.rows());
        }),
        new Case(R3_4, w -> {
            w.check(T, NOTHING, w.a(T));
            var added = Sessions.runStatement(w.session("A"), "INSERT INTO T VALUES (1, 'a'), (2, 'b'), (3, 'c')");
            w.check("has a number of rows", true, added.hasRowCount());
            w.check("has rows", false, added.hasRows());
            w.check("added", 3L, added.rowCount());
            w.check("changed", "2 rows", w.a("UPDATE T SET NAME = 'x' WHERE ID > 1"));
            w.check("removed", "1 rows", w.a("DELETE FROM T WHERE ID = 3"));
        }),
        new Case(R3_5, w -> {
            var answer = Sessions.runStatement(w.session("A"), T);
            w.check("has rows", false, answer.hasRows());
            w.check("has a number of rows", false, answer.hasRowCount());
            w.check("column names", List.of(), answer.columnNames());
            List.of("CREATE INDEX I ON T (NAME)", "COMMIT", "SET SCHEMA APP", "LOCK TABLE T IN SHARE MODE", "DROP TABLE T")
                    .forEach(statement -> w.check(statement, NOTHING, w.a(statement)));
        }),
        new Case(R3_6, w -> {
            w.filled();
            var none = Sessions.runStatement(w.session("A"), "UPDATE T SET NAME = 'x' WHERE ID = 99");
            w.check("number of rows", 0L, none.rowCount());
            w.check("note", List.of("02000"), none.notes().stream().map(note -> note.sqlState()).toList());
            w.check("text of the note", "No row was found for FETCH, UPDATE or DELETE; or the result of a query is an empty table.",
                    none.notes().getFirst().text());
            w.check("removal without a row", "0 rows, note 02000", w.a("DELETE FROM T WHERE ID = 99"));
            w.check("notes of a change with rows", List.of(), Sessions.runStatement(w.session("A"), "DELETE FROM T").notes());
            w.check("notes of a question", List.of(), Sessions.runStatement(w.session("A"), ALL).notes());
            w.check("notes of a definition", List.of(), Sessions.runStatement(w.session("A"), "DROP TABLE T").notes());
        }),
        new Case(R3_7, w -> {
            w.check(T, NOTHING, w.a(T));
            w.check("values in the order of the marks", "1 rows", w.a("INSERT INTO T VALUES (?, ?)", 7L, "seven"));
            w.check("the row", "[[7, seven]]", w.a(ALL));
            w.check("question with two marks", "[[7]]", w.a("SELECT ID FROM T WHERE NAME = ? AND ID > ?", "seven", 3L));
            w.check("the same values in the other order", "22018", w.a("SELECT ID FROM T WHERE NAME = ? AND ID > ?", 3L, "seven"));
        }),
        new Case(R3_8, w -> {
            w.filled();
            w.check("added with values", "1 rows", w.a("INSERT INTO T (NAME, ID) VALUES (?, ?)", "c", 3L));
            w.check("added from a question with a value", "1 rows", w.a("INSERT INTO T SELECT ID + 10, NAME FROM T WHERE ID = ?", 3L));
            w.check("changed with values", "1 rows", w.a("UPDATE T SET NAME = ? WHERE ID = ?", "x", 1L));
            w.check("removed with a value", "1 rows", w.a("DELETE FROM T WHERE NAME = ?", "b"));
            w.check("asked with a value", "[[1, x], [3, c], [13, c]]", w.a("SELECT ID, NAME FROM T WHERE ID >= ? ORDER BY ID", 1L));
        }),
        new Case(R3_9, w -> {
            w.check("sequence table", NOTHING, w.a("CREATE TABLE G (N INT GENERATED ALWAYS AS IDENTITY, A INT)"));
            w.check("first time", "1 rows", w.a("INSERT INTO G (A) VALUES (5)"));
            w.check("the same statement again", "1 rows", w.a("INSERT INTO G (A) VALUES (5)"));
            w.check("rows", "[[1, 5], [2, 5]]", w.a("SELECT N, A FROM G ORDER BY N"));
            w.check("the same question again", "[[1, 5], [2, 5]]", w.a("SELECT N, A FROM G ORDER BY N"));
        }),
        new Case(R3_10, w -> {
            w.filled();
            w.unconfirmed("B");
            w.check("B takes the writer role", "1 rows", w.b("INSERT INTO T VALUES (3, 'c')"));
            try (var threads = Executors.newCachedThreadPool()) {
                var first = threads.submit(() -> w.a("INSERT INTO T VALUES (4, 'd')"));
                w.check("the first statement of A waits for the writer role", true, stillWaits(first));
                var second = threads.submit(() -> w.a(COUNT));
                w.check("the question of A waits behind it, although a question alone never waits", true, stillWaits(second));
                w.check("another session answers meanwhile", "[[2]]", w.run("C", COUNT));
                w.check("B confirms", NOTHING, w.b("COMMIT"));
                w.check("the first statement ends", "1 rows", ended(first));
                w.check("the second statement ran after the first", "[[4]]", ended(second));
            }
        }),
        new Case(R3_11, w -> readsLowerCase(w, "tr-TR")),
        new Case(R3_11, w -> readsLowerCase(w, "ar-EG")));
}

/// Runs statements in lower case while the application has the locale, then asks for the same table in the locale of before.
static void readsLowerCase(World w, String locale) {
    var before = Locale.getDefault();
    Locale.setDefault(Locale.forLanguageTag(locale));
    try {
        w.unconfirmed("A");
        var outcomes = new LinkedHashMap<String, String>();
        outcomes.put("create table item (id int not null primary key, title varchar(10), price decimal(8,2))", NOTHING);
        outcomes.put("create unique index item_title on item (title)", NOTHING);
        outcomes.put("insert into item (id, title, price) values (1, 'in time', 1.50)", "1 rows");
        outcomes.put("commit", NOTHING);
        outcomes.put("update item set title = 'mini' where id = 1", "1 rows");
        outcomes.put("select upper(title), lower('LIST'), cast(id as char(3)) from item where title like 'mi%'", "[[MINI, list, 1  ]]");
        outcomes.put("commit work", NOTHING);
        outcomes.forEach((sql, outcome) -> w.check("%s: `%s`".formatted(locale, sql), outcome, w.a(sql)));
    } finally {
        Locale.setDefault(before);
    }
    w.check("in the earlier locale", "[[1, mini, 1.50]]", w.a("SELECT ID, TITLE, PRICE FROM ITEM"));
}

static List<Case> otherCapabilities() {
    return List.of(
        new Case(R4_1, w -> {
            List.of("CREATE SCHEMA S", "CREATE TABLE S.P (ID INT NOT NULL, NAME VARCHAR(5))", "ALTER TABLE S.P ADD CONSTRAINT P_PK PRIMARY KEY (ID)",
                    "ALTER TABLE S.P ADD COLUMN AGE INT", "CREATE UNIQUE INDEX BY_NAME ON S.P (NAME)", "RENAME INDEX S.BY_NAME TO NAMES",
                    "CREATE VIEW S.V AS SELECT NAME FROM S.P", "CREATE SEQUENCE S.Q", "CREATE SYNONYM S.PEOPLE FOR S.P",
                    "RENAME COLUMN S.P.AGE TO YEARS").forEach(statement -> w.check(statement, NOTHING, w.a(statement)));
            w.check("what schema keeps", "[[ID], [NAME], [YEARS]]", w.a("""
                    SELECT C.COLUMNNAME FROM SYS.SYSCOLUMNS C JOIN SYS.SYSTABLES T ON C.REFERENCEID = T.TABLEID
                    WHERE T.TABLENAME = 'P' ORDER BY C.COLUMNNUMBER"""));
            w.check("rejection of schema", "X0Y32", w.a("CREATE TABLE S.P (A INT)"));
            List.of("DROP SYNONYM S.PEOPLE", "DROP SEQUENCE S.Q RESTRICT", "DROP VIEW S.V", "DROP INDEX S.NAMES", "DROP TABLE S.P",
                    "DROP SCHEMA S RESTRICT").forEach(statement -> w.check(statement, NOTHING, w.a(statement)));
            w.check("removed table", "42Y07", w.a("SELECT ID FROM S.P"));
        }),
        new Case(R4_2, w -> {
            w.filled();
            w.check("shared key", "23505", w.a("INSERT INTO T VALUES (1, 'again')"));
            w.check("value too long", "22001", w.a("INSERT INTO T VALUES (3, 'much too long')"));
            w.check("missing value", "23502", w.a("UPDATE T SET ID = NULL WHERE ID = 1"));
            w.check("emptied", "0 rows", w.a("TRUNCATE TABLE T"));
            w.check("rows", "[]", w.a(ALL));
        }),
        new Case(R4_3, w -> {
            w.filled();
            w.unconfirmed("A");
            w.check("removed", "2 rows", w.a("DELETE FROM T"));
            w.check("undone", NOTHING, w.a("ROLLBACK WORK"));
            w.check("rows after the undo", TWO_ROWS, w.a(ALL));
            w.check("removed again", "2 rows", w.a("DELETE FROM T"));
            w.check("confirmed", NOTHING, w.a("COMMIT WORK"));
            w.check("rows seen by B", "[]", w.b(ALL));
        }),
        new Case(R4_4, w -> {
            w.filled();
            w.unconfirmed("A");
            w.check("row before the savepoint", "1 rows", w.a("INSERT INTO T VALUES (3, 'c')"));
            w.check("savepoint", NOTHING, w.a("SAVEPOINT S ON ROLLBACK RETAIN CURSORS"));
            w.check("row after the savepoint", "1 rows", w.a("INSERT INTO T VALUES (4, 'd')"));
            w.check("undo to the savepoint", NOTHING, w.a("ROLLBACK TO SAVEPOINT S"));
            w.check("rows", "[[3]]", w.a(COUNT));
            w.check("release", NOTHING, w.a("RELEASE SAVEPOINT S"));
            w.check("undo to the released savepoint", "3B001", w.a("ROLLBACK TO SAVEPOINT S"));
        }),
        new Case(R4_5, w -> {
            w.filled();
            w.unconfirmed("A");
            w.check("exclusive lock", NOTHING, w.a("LOCK TABLE T IN EXCLUSIVE MODE"));
            w.check("writer role", true, w.database().work().writer().isPresent());
            w.check("lock of a missing table", NO_TABLE, w.a("LOCK TABLE NOPE IN SHARE MODE"));
            w.check("isolation level of zdb", NOTHING, w.a("SET ISOLATION READ COMMITTED"));
            w.check("another isolation level", "0A000", w.a("SET CURRENT ISOLATION = RR"));
        }),
        new Case(R4_6, w -> {
            w.filled();
            w.unconfirmed("A");
            Sessions.openCursor(w.session("A"), "C", "SELECT ID, NAME FROM T FOR UPDATE");
            w.check("first row", "[1, a]", step(w, "A", "C"));
            w.check("change of the current row", "1 rows", w.a("UPDATE T SET NAME = 'x' WHERE CURRENT OF C"));
            w.check("second row", "[2, b]", step(w, "A", "C"));
            w.check("removal of the current row", "1 rows", w.a("DELETE FROM T WHERE CURRENT OF C"));
            w.check("removal without a current row", "24000", w.a("DELETE FROM T WHERE CURRENT OF C"));
            w.check("rows", "[[1, x]]", w.a(ALL));
        }),
        new Case(R4_7, w -> {
            w.check("A declares", NOTHING, w.a("DECLARE GLOBAL TEMPORARY TABLE W (A INT) NOT LOGGED"));
            w.check("A declares it again", "X0Y32", w.a("DECLARE GLOBAL TEMPORARY TABLE W (A INT) NOT LOGGED"));
            w.check("B declares a table of the same name", NOTHING, w.b("DECLARE GLOBAL TEMPORARY TABLE W (B INT) NOT LOGGED"));
            w.check("tables that every session sees", "[]", w.a("SELECT TABLENAME FROM SYS.SYSTABLES WHERE TABLENAME = 'W'"));
        }));
}

static List<Case> currentSchema() {
    return List.of(
        new Case(R5_1, w -> {
            w.check("schema", NOTHING, w.a("CREATE SCHEMA S"));
            w.check("switch", NOTHING, w.a("SET SCHEMA S"));
            w.check("current schema", "S", w.session("A").session().currentSchema());
            w.check("switch back", NOTHING, w.a("SET CURRENT SCHEMA = APP"));
            w.check("current schema", "APP", w.session("A").session().currentSchema());
            w.check("missing schema", "42Y07", w.a("SET SCHEMA NOPE"));
            w.check("current schema after the rejection", "APP", w.session("A").session().currentSchema());
        }),
        new Case(R5_2, w -> {
            w.filled();
            w.unconfirmed("A");
            w.check("schema", NOTHING, w.a("CREATE SCHEMA S"));
            w.check("switch", NOTHING, w.a("SET SCHEMA S"));
            w.check("definition", NOTHING, w.a("CREATE TABLE T (ID INT, NAME VARCHAR(10))"));
            w.check("added", "1 rows", w.a("INSERT INTO T VALUES (9, 'z')"));
            w.check("changed", "1 rows", w.a("UPDATE T SET NAME = 'y'"));
            w.check("asked", "[[9, y]]", w.a(ALL));
            w.check("asked with a question inside", "[[9]]", w.a("SELECT ID FROM T WHERE ID IN (SELECT ID FROM T)"));
            w.check("locked", NOTHING, w.a("LOCK TABLE T IN EXCLUSIVE MODE"));
            Sessions.openCursor(w.session("A"), "C", "SELECT ID FROM T FOR UPDATE");
            w.check("cursor", "[9]", step(w, "A", "C"));
            w.check("removed", "1 rows", w.a("DELETE FROM T"));
            w.check("the table of APP", TWO_ROWS, w.a("SELECT ID, NAME FROM APP.T ORDER BY ID"));
            w.check("a table that only APP holds", NOTHING, w.a("CREATE TABLE APP.ONLY_APP (A INT)"));
            w.check("asked without the schema name", NO_TABLE, w.a("SELECT A FROM ONLY_APP"));
            w.check("locked without the schema name", NO_TABLE, w.a("LOCK TABLE ONLY_APP IN SHARE MODE"));
        }));
}

static List<Case> rejected() {
    return List.of(
        new Case(R6_1, w -> {
            w.check("empty text", SYNTAX, w.a(""));
            w.check("blank text", SYNTAX, w.a("  \n "));
        }),
        new Case(R6_2, w -> {
            w.filled();
            w.check("two statements", SYNTAX, w.a("DELETE FROM T; DELETE FROM T"));
            w.check("a statement with an end mark", SYNTAX, w.a("DELETE FROM T;"));
            w.check("neither ran", TWO_ROWS, w.a(ALL));
            w.check("an end mark inside a text value", "1 rows", w.a("INSERT INTO T VALUES (3, 'x;y')"));
        }),
        new Case(R6_3, w -> {
            w.filled();
            w.check("no statement at all", SYNTAX, w.a("EXPLAIN SELECT 1"));
            w.check("outside the subset of schema", SYNTAX, w.a("CREATE TRIGGER X AFTER INSERT ON T"));
            w.check("outside the subset of transactions", "0A000", w.a("SET ISOLATION SERIALIZABLE"));
            w.check("outside the subset of query", "0A000", w.a("SELECT ID FROM T WHERE ID > ALL (SELECT ID FROM T)"));
            w.check("statement confirmation as text", SYNTAX, w.a("AUTOCOMMIT OFF"));
        }),
        new Case(R6_4, w -> {
            w.filled();
            w.check("question with a value too few", "07000", w.a("SELECT ID FROM T WHERE ID = ? AND NAME = ?", 1L));
            w.check("question with a value too many", "XCL13", w.a("SELECT ID FROM T WHERE ID = ?", 1L, 2L));
            w.check("change with a value too few", "07000", w.a("INSERT INTO T VALUES (?, ?)", 5L));
            w.check("change with a value too many", "XCL13", w.a("DELETE FROM T WHERE ID = ?", 1L, 2L));
            w.check("removal without marks with a value", "XCL13", w.a("DELETE FROM T", 1L));
            w.check("definition with a value", "XCL13", w.a("CREATE TABLE U (A INT)", 1L));
            w.check("nothing ran", TWO_ROWS, w.a(ALL));
            w.check("the definition did not run", NO_TABLE, w.a("SELECT A FROM U"));
        }),
        new Case(R6_5, w -> {
            w.check("rejection of schema", "ERROR 42Y55: 'DROP TABLE' cannot be performed on 'NOPE' because it does not exist.",
                    rejection(() -> Sessions.runStatement(w.session("A"), "DROP TABLE NOPE")));
            w.check("rejection of transactions", "ERROR 3B001: SAVEPOINT, S does not  exist or is not active in the current transaction.",
                    rejection(() -> Sessions.runStatement(w.session("A"), "RELEASE SAVEPOINT S")));
            w.check("rejection of query", "ERROR 42X05: Table/View 'NOPE' does not exist.",
                    rejection(() -> Sessions.runStatement(w.session("A"), "SELECT A FROM NOPE")));
        }),
        new Case(R6_6, w -> {
            w.filled();
            w.unconfirmed("A");
            w.check("two rows, the second with a shared key", "23505", w.a("INSERT INTO T VALUES (3, 'c'), (1, 'again')"));
            w.check("rows of the session", TWO_ROWS, w.a(ALL));
        }),
        new Case(R6_7, w -> {
            w.filled();
            w.unconfirmed("A");
            w.check("row", "1 rows", w.a("INSERT INTO T VALUES (3, 'c')"));
            w.check("failed statement", "23505", w.a("INSERT INTO T VALUES (3, 'again')"));
            w.check("rejected statement", SYNTAX, w.a("NO STATEMENT"));
            w.check("the earlier row of the unit of work", "[[3]]", w.a(COUNT));
            w.check("still unconfirmed for B", "[[2]]", w.b(COUNT));
            w.check("confirmation", NOTHING, w.a("COMMIT"));
            w.check("confirmed for B", "[[3]]", w.b(COUNT));
        }));
}

static List<Case> cursors() {
    return List.of(
        new Case(R7_1, w -> {
            w.filled();
            w.unconfirmed("A");
            Sessions.openCursor(w.session("A"), "C", "SELECT ID, NAME FROM T WHERE ID > ? FOR UPDATE", 1L);
            w.check("first row of the cursor", "[2, b]", step(w, "A", "C"));
            w.check("writer role, as query states for a marking question", true, w.database().work().writer().isPresent());
        }),
        new Case(R7_2, w -> {
            w.filled();
            w.unconfirmed("A");
            Sessions.openCursor(w.session("A"), "C", "SELECT ID, NAME FROM T FOR UPDATE");
            w.check("first step", "[1, a]", step(w, "A", "C"));
            w.check("second step", "[2, b]", step(w, "A", "C"));
        }),
        new Case(R7_3, w -> {
            w.filled();
            w.unconfirmed("A");
            Sessions.openCursor(w.session("A"), "C", "SELECT ID FROM T WHERE ID = 1 FOR UPDATE");
            w.check("the only row", "[1]", step(w, "A", "C"));
            w.check("behind the last row", "no more rows", step(w, "A", "C"));
            w.check("again", "no more rows", step(w, "A", "C"));
        }),
        new Case(R7_4, w -> {
            w.filled();
            w.unconfirmed("A");
            Sessions.openCursor(w.session("A"), "C", "SELECT ID FROM T FOR UPDATE");
            Sessions.closeCursor(w.session("A"), "C");
            w.check("step of the closed cursor", "42X30", step(w, "A", "C"));
            w.check("a cursor of the same name opens again", "done", done(() -> Sessions.openCursor(w.session("A"), "C", "SELECT ID FROM T FOR UPDATE")));
        }),
        new Case(R7_5, w -> {
            w.filled();
            w.unconfirmed("A");
            w.check("step of a missing cursor", "42X30", step(w, "A", "NOPE"));
            w.check("close of a missing cursor", "42X30", done(() -> Sessions.closeCursor(w.session("A"), "NOPE")));
            w.check("cursor on a missing table", NO_TABLE, done(() -> Sessions.openCursor(w.session("A"), "C", "SELECT A FROM NOPE FOR UPDATE")));
            w.check("cursor on a question that marks nothing", "0A000", done(() -> Sessions.openCursor(w.session("A"), "C", ALL)));
            w.check("cursor with a value too few", "07000",
                    done(() -> Sessions.openCursor(w.session("A"), "C", "SELECT ID FROM T WHERE ID = ? FOR UPDATE")));
            Sessions.openCursor(w.session("A"), "C", "SELECT ID FROM T FOR UPDATE");
            w.check("second cursor of the same name", "X0X60", done(() -> Sessions.openCursor(w.session("A"), "C", "SELECT ID FROM T FOR UPDATE")));
            w.check("cursor of another session", "42X30", step(w, "B", "C"));
        }));
}

static List<Case> close() {
    return List.of(
        new Case(R8_1, w -> {
            w.filled();
            w.unconfirmed("A");
            w.check("unconfirmed row", "1 rows", w.a("INSERT INTO T VALUES (3, 'c')"));
            w.check("unconfirmed table", NOTHING, w.a("CREATE TABLE U (A INT)"));
            Sessions.closeSession(w.session("A"));
            w.check("rows seen by B", TWO_ROWS, w.b(ALL));
            w.check("table seen by B", NO_TABLE, w.b("SELECT A FROM U"));
            w.check("writer role", Optional.empty(), w.database().work().writer());
            w.check("B takes the writer role without a wait", "1 rows", w.b("INSERT INTO T VALUES (3, 'c')"));
        }),
        new Case(R8_2, w -> {
            w.filled();
            w.unconfirmed("A");
            var session = w.session("A");
            Sessions.openCursor(session, "C", "SELECT ID FROM T FOR UPDATE");
            w.check("cursor before the close", "[1]", step(w, "A", "C"));
            Sessions.closeSession(session);
            w.check("open units of work", List.of(), w.database().work().open());
            w.check("step after the close", NO_CONNECTION, step(w, "A", "C"));
        }),
        new Case(R8_4, w -> {
            w.filled();
            w.check("close", "done", done(() -> Sessions.closeSession(w.session("A"))));
            w.check("close of a session that sent nothing", "done", done(() -> Sessions.closeSession(w.session("B"))));
            w.check("session state", false, w.session("A").session().isOpen());
        }),
        new Case(R8_5, w -> {
            w.filled();
            Sessions.closeSession(w.session("A"));
            w.unconfirmed("B");
            w.check("unconfirmed row of B", "1 rows", w.b("INSERT INTO T VALUES (3, 'c')"));
            w.check("second close", "done", done(() -> Sessions.closeSession(w.session("A"))));
            w.check("third close", "done", done(() -> Sessions.closeSession(w.session("A"))));
            w.check("B keeps its unit of work", "[[3]]", w.b(COUNT));
        }),
        new Case(R8_6, w -> {
            w.filled();
            var session = w.session("A");
            Sessions.closeSession(session);
            w.check("statement", NO_CONNECTION, w.a(ALL));
            w.check("statement confirmation", NO_CONNECTION, done(() -> Sessions.chooseConfirmation(session, false)));
            w.check("cursor", NO_CONNECTION, done(() -> Sessions.openCursor(session, "C", "SELECT ID FROM T FOR UPDATE")));
            w.check("step", NO_CONNECTION, step(w, "A", "C"));
            w.check("close of a cursor", NO_CONNECTION, done(() -> Sessions.closeCursor(session, "C")));
            w.check("error", "ERROR 08003: No current connection.", rejection(() -> Sessions.runStatement(session, ALL)));
            w.check("another session still answers", TWO_ROWS, w.b(ALL));
        }),
        new Case(R8_7, w -> {
            w.filled();
            var session = w.session("A");
            w.databases().stopDatabase(w.database());
            w.check("statement", NO_CONNECTION, w.a(ALL));
            w.check("change", NO_CONNECTION, w.a(T_ROWS));
            w.check("schema switch", NO_CONNECTION, w.a("SET SCHEMA APP"));
            w.check("temporary table", NO_CONNECTION, w.a("DECLARE GLOBAL TEMPORARY TABLE W (A INT) NOT LOGGED"));
            w.check("statement confirmation", NO_CONNECTION, done(() -> Sessions.chooseConfirmation(session, false)));
            w.check("step", NO_CONNECTION, step(w, "A", "C"));
            w.check("close after the stop", "done", done(() -> Sessions.closeSession(session)));
        }),
        new Case(R8_8, w -> {
            w.filled();
            w.unconfirmed("A");
            w.check("unconfirmed row of A", "1 rows", w.a("INSERT INTO T VALUES (3, 'c')"));
            Sessions.closeSession(w.session("C"));
            IntStream.range(0, 50).forEach(number -> w.check("question of B", "[[2]]", w.b(COUNT)));
            w.check("A is still open", true, w.session("A").session().isOpen());
            w.check("A still holds its unit of work", "[[3]]", w.a(COUNT));
            w.check("A confirms", NOTHING, w.a("COMMIT"));
            w.check("B sees it", "[[3]]", w.b(COUNT));
        }));
}

static List<RecordedEvent> statementEvents(World w, Runnable work) {
    return recorded(StatementEvent.class, w.database().database().toString(), work);
}

static List<Case> events() {
    return List.of(
        new Case(R9_1, w -> {
            var statements = List.of(T, "INSERT INTO T VALUES (1, 'a')", "UPDATE T SET NAME = 'b'", ALL, "(SELECT ID FROM T)",
                    "values 1", "SET SCHEMA APP", "DELETE FROM T", "TRUNCATE TABLE T", "DROP TABLE T", "COMMIT", "ROLLBACK");
            var events = statementEvents(w, () -> statements.forEach(w::a));
            w.check("kinds", List.of("CREATE", "INSERT", "UPDATE", "SELECT", "SELECT", "VALUES", "SET", "DELETE", "TRUNCATE", "DROP",
                    "COMMIT", "ROLLBACK"), fields(events, "kind"));
            w.filled();
            var cursor = statementEvents(w, () -> Sessions.openCursor(w.session("A"), "C", "SELECT ID FROM T FOR UPDATE"));
            w.check("named cursor", List.of("SELECT 0 success"), fields(cursor, "kind", "rows", "outcome"));
        }),
        new Case(R9_2, w -> {
            var events = statementEvents(w, () -> List.of(T, T_ROWS, ALL, "SELECT ID FROM T WHERE ID = 9", "DELETE FROM T WHERE ID = 1", "COMMIT")
                    .forEach(w::a));
            w.check("rows", List.of("0 success", "2 success", "2 success", "0 success", "1 success", "0 success"),
                    fields(events, "rows", "outcome"));
        }),
        new Case(R9_3, w -> {
            w.filled();
            var events = statementEvents(w, () -> List.of("INSERT INTO T VALUES (1, 'z')", "SELECT A FROM NONE", "", ALL).forEach(w::a));
            w.check("outcomes", List.of("INSERT 0 rejected 23505", "SELECT 0 rejected 42X05", "OTHER 0 rejected 42X01", "SELECT 2 success"),
                    fields(events, "kind", "rows", "outcome", "sqlState"));
            Sessions.closeSession(w.session("A"));
            var closed = statementEvents(w, () -> w.check("missing statement", NO_CONNECTION, w.a(null)));
            w.check("closed session", List.of("OTHER rejected 08003"), fields(closed, "kind", "outcome", "sqlState"));
        }),
        new Case(R9_4, w -> {
            var events = statementEvents(w, () -> List.of("hunter2 is the password", "'hunter2'", "SELECTED").forEach(w::a));
            w.check("kinds", List.of("OTHER", "OTHER", "OTHER"), fields(events, "kind"));
        }),
        new Case(R9_5, w -> {
            w.check("table", NOTHING, w.a(T));
            var events = statementEvents(w, () -> {
                w.a("INSERT INTO T VALUES (1, 'hunter2')");
                w.a("INSERT INTO T VALUES (?, ?)", 2L, "hunter2");
                w.a("SELECT ID FROM T WHERE NAME = 'hunter2'");
                w.a("SELECT HUNTER2 FROM T");
                w.a("hunter2");
            });
            w.check("events", 5, events.size());
            w.check("events that hold the secret", List.of(),
                    events.stream().map(String::valueOf).filter(event -> event.toLowerCase().contains("hunter2")).toList());
        }));
}

static List<RecordedEvent> textEvents(World w, Runnable work) {
    return recorded(StatementTextEvent.class, w.database().database().toString(), work);
}

static List<Case> textEvents() {
    return List.of(
        new Case(R10_1, w -> {
            w.filled();
            var lines = "SELECT ID\n  FROM T -- 'ä'\n WHERE NAME = 'b'";
            var longText = "SELECT ID FROM T WHERE NAME = '%s'".formatted("x".repeat(200_000));
            var question = "SELECT ID FROM T FOR UPDATE";
            var events = textEvents(w, () -> {
                w.a(lines);
                w.a(longText);
                Sessions.openCursor(w.session("A"), "C", question);
            });
            w.check("texts", List.of(lines, longText, question), fields(events, "sql"));
            var alone = recorded(StatementTextEvent.class, w.database().database().toString(), () -> w.a(ALL), recording -> {
                recording.disable(StatementEvent.class);
                recording.enable(StatementTextEvent.class).withoutThreshold();
            });
            w.check("text without the statement event", List.of("SELECT " + ALL), fields(alone, "kind", "sql"));
        }),
        new Case(R10_2, w -> {
            var database = w.database().database().toString();
            w.check("text events", List.of(), recorded(StatementTextEvent.class, database, () -> w.a(T), _ -> {}));
            w.check("statement events", 1, recorded(StatementEvent.class, database, () -> w.a(T_ROWS), _ -> {}).size());
        }),
        new Case(R10_3, w -> {
            var name = w.database().database().toString();
            var events = textEvents(w, () -> List.of(T, "SELECT A FROM T", "hello").forEach(w::a));
            w.check("fields", List.of(name + " CREATE success", name + " SELECT rejected 42X04", name + " OTHER rejected 42X01"),
                    fields(events, "database", "kind", "outcome", "sqlState"));
        }),
        new Case(R10_4, w -> {
            w.check("table", NOTHING, w.a(T));
            var events = textEvents(w, () -> w.a("INSERT INTO T VALUES (?, ?)", 7L, "hunter2"));
            w.check("text", List.of("INSERT INTO T VALUES (?, ?)"), fields(events, "sql"));
            w.check("event with the value", false, events.toString().contains("hunter2"));
        }),
        new Case(R10_5, w -> {
            w.filled();
            var database = w.database().database().toString();
            w.check("shorter than an hour", List.of(), recorded(StatementTextEvent.class, database, () -> w.a(ALL),
                    recording -> recording.enable(StatementTextEvent.class).withThreshold(Duration.ofHours(1))));
            w.check("longer than a nanosecond", 1, recorded(StatementTextEvent.class, database, () -> w.a(ALL),
                    recording -> recording.enable(StatementTextEvent.class).withThreshold(Duration.ofNanos(1))).size());
        }));
}

void main() {
    for (var c : cases()) {
        c.scenario().accept(World.of(c.req()));
    }
}
