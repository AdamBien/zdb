import static airhacks.zdb.recovery.Requirement.Rn.*;
import airhacks.zdb.query.boundary.QueryStatements;
import airhacks.zdb.query.control.OpenCursors;
import airhacks.zdb.recovery.Requirement.Rn;
import airhacks.zdb.recovery.boundary.Databases;
import airhacks.zdb.recovery.control.RunningDatabase;
import airhacks.zdb.recovery.control.Started;
import airhacks.zdb.recovery.entity.ConfirmationEvent;
import airhacks.zdb.recovery.entity.StartEvent;
import airhacks.zdb.recovery.entity.UsageEvent;
import airhacks.zdb.rows.boundary.RowStatements;
import airhacks.zdb.schema.boundary.SchemaStatements;
import airhacks.zdb.schema.control.Rejection;
import airhacks.zdb.transactions.boundary.TransactionStatements;
import airhacks.zdb.transactions.control.Session;
import airhacks.zdb.transactions.entity.UnitOfWork;
import jdk.jfr.Event;
import jdk.jfr.Name;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;

static final String OK = "OK";
static final String OFF = "AUTOCOMMIT OFF";
static final String T = "CREATE TABLE T (ID INT NOT NULL PRIMARY KEY, NAME VARCHAR(10))";
static final String T_ROWS = "INSERT INTO T VALUES (1, 'a'), (2, 'b')";
static final String THIRD = "INSERT INTO T VALUES (3, 'c')";
static final String ALL = "SELECT ID, NAME FROM T ORDER BY ID";
static final String COUNT = "SELECT COUNT(*) FROM T";
static final String TWO_ROWS = "[[1, a], [2, b]]";
static final String NO_TABLE = "42X05";
static final String NO_CONNECTION = "08003";
static final String DAMAGED = "ZDB01";
static final String LOG = "zdb.log";
static final String STORAGE_FAILED = "XSLA4";
static final String LARGE = "CREATE TABLE LARGE (ID INT, V VARCHAR(30000))";
static final String LARGE_COUNT = "SELECT COUNT(*) FROM LARGE";
/// The largest file of an application with little storage, in the blocks of `ulimit`: 100 or 200 kB, as the shell counts.
/// The entry of eight large rows exceeds it on its own, so the test does not depend on how the system counts an appended file.
static final int STORAGE_LIMIT = 200;

/// One session of the application on a running database.
record Client(Session session, TransactionStatements transactions, SchemaStatements schema, RowStatements rows,
        QueryStatements query) {

    static Client of(RunningDatabase running) {
        var session = new Session(running.work());
        var cursors = new OpenCursors();
        return new Client(session, new TransactionStatements(session, running.definitions()),
                new SchemaStatements(running.definitions()), new RowStatements(running.definitions(), running.storedRows(), cursors),
                new QueryStatements(session, running.definitions(), running.storedRows(), cursors));
    }

    String statement(String sql) {
        var words = sql.strip().toUpperCase().split("\\s+");
        switch (words[0]) {
            case "AUTOCOMMIT" -> transactions.chooseConfirmation(sql);
            case "COMMIT" -> transactions.confirmWork(sql);
            case "ROLLBACK" -> transactions.undoWork(sql);
            case "CREATE" -> session.run(unit -> define(unit, words[1], sql));
            case "INSERT" -> session.run(unit -> rows.addRows(unit, sql));
            case "UPDATE" -> session.run(unit -> rows.changeRows(unit, sql));
            case "OPEN" -> query.openCursor(words[1], sql.strip().substring("OPEN ".length() + words[1].length()));
            case "STEP" -> {
                return String.valueOf(query.stepCursor(words[1]).orElse(List.of()));
            }
            default -> {
                return String.valueOf(query.askQuestion(sql).rows());
            }
        }
        return OK;
    }

    void define(UnitOfWork unit, String kind, String sql) {
        switch (kind) {
            case "TABLE" -> schema.defineTable(unit, sql);
            case "VIEW" -> schema.defineView(unit, sql);
            default -> schema.defineIndex(unit, sql);
        }
    }

    /// The answer of the statement, or the SQL state of its rejection.
    String run(String sql) {
        return outcome(() -> statement(sql));
    }

    boolean isWriter() {
        return session.unit().map(UnitOfWork::holdsWriterRole).orElse(false);
    }
}

static String outcome(Supplier<String> action) {
    try {
        return action.get();
    } catch (Rejection rejection) {
        return rejection.sqlState();
    } catch (airhacks.zdb.transactions.control.Rejection rejection) {
        return rejection.sqlState();
    }
}

static String message(Runnable action) {
    try {
        action.run();
        return OK;
    } catch (Rejection | airhacks.zdb.transactions.control.Rejection rejection) {
        return rejection.getMessage();
    }
}

/// What one case works with: an application, an empty folder for its places, and the check that names the statement.
record World(Rn req, Databases databases, Path folder) {

    static World of(Rn req) {
        try {
            return new World(req, new Databases(), Files.createTempDirectory("zdb-recovery-"));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    Path place() {
        return folder.resolve("db");
    }

    Path log() {
        return place().resolve(LOG);
    }

    Started start() {
        return databases.startDatabase(place());
    }

    String startOutcome(Path place) {
        return outcome(() -> databases.startDatabase(place).note().text());
    }

    /// A started database at the place with table T and two confirmed rows.
    RunningDatabase filled() {
        var running = start().running();
        var client = Client.of(running);
        check("create T", OK, client.run(T));
        check("fill T", OK, client.run(T_ROWS));
        return running;
    }

    void stop(RunningDatabase running) {
        databases.stopDatabase(running);
    }

    /// Starts the database again and asks one question.
    String afterStart(String question) {
        return Client.of(start().running()).run(question);
    }

    void check(String subject, Object expected, Object actual) {
        assert expected.equals(actual) : "%s — %s — %s expected %s but was %s".formatted(req, req.statement(), subject, expected, actual);
    }

    /// Runs a second application on the place and returns when it says "ready".
    Process other(String... statementsThenEnd) {
        var command = new ArrayList<>(List.of(ProcessHandle.current().info().command().orElse("java"), "-ea", "--source", "25",
                "--class-path", System.getProperty("java.class.path"), "test/OtherApplication.java", place().toString()));
        command.addAll(List.of(statementsThenEnd));
        try {
            var process = new ProcessBuilder(command).redirectErrorStream(true).start();
            var said = process.inputReader().readLine();
            check("the other application", "ready", String.valueOf(said));
            return process;
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    /// What a second application says that runs the statements with little storage and then crashes: each rejection, then "ready".
    List<String> withLittleStorage(List<String> statements) {
        var command = new ArrayList<>(List.of("sh", "-c", "ulimit -f " + STORAGE_LIMIT + "; exec \"$@\"", "sh",
                ProcessHandle.current().info().command().orElse("java"), "-ea", "--source", "25",
                "--class-path", System.getProperty("java.class.path"), "test/OtherApplication.java", place().toString()));
        command.addAll(statements);
        command.add("HALT");
        try {
            return new ProcessBuilder(command).redirectErrorStream(true).start().inputReader().lines().toList();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    void crashed(String... statements) {
        var command = new ArrayList<>(List.of(statements));
        command.add("HALT");
        ended(other(command.toArray(String[]::new)));
    }

    void ended(Process process) {
        try {
            process.getOutputStream().close();
            process.waitFor();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        }
    }

    long logSize() {
        return size(log());
    }

    /// The names and contents of everything at a place.
    String fingerprint(Path place) {
        if (!Files.isDirectory(place)) {
            return Files.exists(place) ? "file:" + size(place) : "nothing";
        }
        try (var content = Files.list(place)) {
            return content.sorted().map(file -> file.getFileName() + ":" + Arrays.hashCode(bytes(file))).collect(Collectors.joining(","));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}

static long size(Path file) {
    try {
        return Files.size(file);
    } catch (IOException failure) {
        throw new UncheckedIOException(failure);
    }
}

static byte[] bytes(Path file) {
    try {
        return Files.isDirectory(file) ? new byte[0] : Files.readAllBytes(file);
    } catch (IOException failure) {
        throw new UncheckedIOException(failure);
    }
}

static void write(Path file, byte[] bytes) {
    try {
        Files.createDirectories(file.getParent());
        Files.write(file, bytes);
    } catch (IOException failure) {
        throw new UncheckedIOException(failure);
    }
}

static String largeRow(int id) {
    return "INSERT INTO LARGE VALUES (" + id + ", '" + "x".repeat(30_000) + "')";
}

static List<String> largeRows(int rows) {
    return IntStream.rangeClosed(1, rows).mapToObj(id -> largeRow(id)).toList();
}

/// Confirms large rows until the storage is full. Every rejection has to name the storage.
/// Returns the number of the confirmed rows.
static long fillStorage(World w) {
    var rows = largeRows(8);
    var said = w.withLittleStorage(Stream.concat(Stream.of(LARGE), rows.stream()).toList());
    var rejected = said.stream().filter(STORAGE_FAILED::equals).count();
    w.check("last word of the application", "ready", said.getLast());
    w.check("any other word", rejected + 1, (long) said.size());
    w.check("full storage", true, rejected > 0);
    return rows.size() - rejected;
}

/// Leaves in the journal what a failed confirmation leaves when the file cannot be cut either: a copy of the last entry
/// without its last bytes. `earlier` is the journal before that entry.
static void leavePartialEntry(World w, byte[] earlier) {
    var bytes = bytes(w.log());
    var partial = Arrays.copyOfRange(bytes, earlier.length, bytes.length - 10);
    try {
        Files.write(w.log(), partial, StandardOpenOption.APPEND);
    } catch (IOException failure) {
        throw new UncheckedIOException(failure);
    }
}

/// Host storage fails for the journal: a folder takes the place of the file. Returns the bytes to repair it with.
static byte[] breakStorage(World w) {
    var intact = bytes(w.log());
    try {
        Files.delete(w.log());
        Files.createDirectory(w.log());
    } catch (IOException failure) {
        throw new UncheckedIOException(failure);
    }
    return intact;
}

static void repairStorage(World w, byte[] intact) {
    try {
        Files.delete(w.log());
    } catch (IOException failure) {
        throw new UncheckedIOException(failure);
    }
    write(w.log(), intact);
}

/// The events of one kind that the work leaves behind for one database, in the order of their start.
/// A periodic event is emitted once, after the work.
static List<RecordedEvent> recorded(Class<? extends Event> type, String database, Runnable work) {
    try (var recording = new Recording()) {
        recording.enable(type).withoutThreshold().with("period", "endChunk");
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
    return List.of(
        new Case(R1_1, w -> {
            var client = Client.of(w.databases().startDatabase(w.folder().resolve("not").resolve("yet").resolve("there")).running());
            w.check("a table in the new database", NO_TABLE, client.run(ALL));
            w.check("the place", true, Files.isDirectory(w.folder().resolve("not").resolve("yet").resolve("there")));
        }),
        new Case(R1_2, w -> {
            w.stop(w.filled());
            w.check("rows after the start", TWO_ROWS, w.afterStart(ALL));
        }),
        new Case(R1_3, w -> {
            var running = w.start().running();
            w.check("running", true, running.database().isRunning());
            w.check("first statement of a session", OK, Client.of(running).run(T));
            w.check("second session", "[]", Client.of(running).run(ALL));
        }),
        new Case(R1_4, w -> w.check("note", "new", w.start().note().text())),
        new Case(R1_5, w -> {
            w.stop(w.filled());
            w.check("note", "stopped in order", w.start().note().text());
        }),
        new Case(R1_6, w -> {
            w.crashed(T, T_ROWS);
            w.check("note", "recovered after a crash", w.start().note().text());
        }),
        new Case(R1_7, w -> {
            var first = w.filled();
            var second = w.start();
            w.check("note", "already running", second.note().text());
            w.check("the same running database", true, first == second.running());
        }),
        new Case(R1_8, w -> {
            var client = Client.of(w.filled());
            w.check("unit of work stays open", OK, client.run(OFF));
            w.check("unfinished row", OK, client.run(THIRD));
            w.start();
            w.check("unfinished row after the second start", "[[3]]", client.run(COUNT));
            w.check("writer role after the second start", true, client.isWriter());
        }),
        new Case(R2_1, w -> {
            var running = w.filled();
            var client = Client.of(running);
            List.of("CREATE TABLE V (N INT GENERATED ALWAYS AS IDENTITY, D DECIMAL(7,2), F DOUBLE, C CHAR(3), B BOOLEAN, W DATE, CONSTRAINT POSITIVE CHECK (D > 0))",
                    "INSERT INTO V (D, F, C, B, W) VALUES (12.50, 2.5, 'x', TRUE, '2024-03-05'), (0.01, NULL, NULL, FALSE, NULL)",
                    "CREATE UNIQUE INDEX BY_NAME ON T (NAME)", "CREATE VIEW NAMES AS SELECT NAME FROM T WHERE ID > 1",
                    "UPDATE T SET NAME = 'z' WHERE ID = 2").forEach(sql -> w.check(sql, OK, client.run(sql)));
            var before = client.run("SELECT * FROM V ORDER BY N");
            w.stop(running);
            var after = Client.of(w.start().running());
            w.check("rows of every kind of value", before, after.run("SELECT * FROM V ORDER BY N"));
            w.check("changed row", "[[1, a], [2, z]]", after.run(ALL));
            w.check("view", "[[z]]", after.run("SELECT NAME FROM NAMES"));
            w.check("index without shared values", "23505", after.run("INSERT INTO T VALUES (5, 'z')"));
            w.check("next automatic number", OK, after.run("INSERT INTO V (D) VALUES (9)"));
            w.check("automatic numbers", "[[1], [2], [3]]", after.run("SELECT N FROM V ORDER BY N"));
            w.check("check", "23513", after.run("INSERT INTO V (D) VALUES (-1)"));
            w.stop(w.start().running());
            w.stop(w.start().running());
            var later = Client.of(w.start().running());
            w.check("automatic number after a second start", OK, later.run("INSERT INTO V (D) VALUES (8)"));
            w.check("automatic numbers after a second start", "[[1], [2], [3], [4]]", later.run("SELECT N FROM V ORDER BY N"));
        }),
        new Case(R2_2, w -> {
            var running = w.filled();
            var client = Client.of(running);
            List.of(OFF, THIRD, "CREATE TABLE U (A INT)").forEach(sql -> w.check(sql, OK, client.run(sql)));
            w.stop(running);
            var after = Client.of(w.start().running());
            w.check("rows", TWO_ROWS, after.run(ALL));
            w.check("unfinished table", NO_TABLE, after.run("SELECT A FROM U"));
        }),
        new Case(R2_3, w -> {
            w.crashed(T, T_ROWS, OFF, THIRD, "CREATE TABLE U (A INT)");
            var after = Client.of(w.start().running());
            w.check("confirmed rows", TWO_ROWS, after.run(ALL));
            w.check("unfinished table", NO_TABLE, after.run("SELECT A FROM U"));
        }),
        new Case(R2_4, w -> {
            w.stop(w.filled());
            var whole = bytes(w.log());
            write(w.log(), Arrays.copyOf(whole, whole.length - 3));
            var started = w.start();
            w.check("note after a write cut short", "recovered after a crash", started.note().text());
            w.check("rows after a write cut short", TWO_ROWS, Client.of(started.running()).run(ALL));
            w.stop(started.running());
            var longer = Arrays.copyOf(bytes(w.log()), (int) w.logSize() + 5);
            write(w.log(), longer);
            w.check("rows after a write that only began", TWO_ROWS, w.afterStart(ALL));
        }),
        new Case(R3_1, w -> {
            var client = Client.of(w.filled());
            var before = w.logSize();
            w.check("confirmed statement", OK, client.run(THIRD));
            w.check("host storage holds more", true, w.logSize() > before);
        }),
        new Case(R3_2, w -> {
            var client = Client.of(w.filled());
            w.check(OFF, OK, client.run(OFF));
            var before = w.logSize();
            w.check("unfinished row", OK, client.run(THIRD));
            w.check("host storage before the confirmation", before, w.logSize());
            w.check("confirmation", OK, client.run("COMMIT"));
            w.check("host storage at the return of the confirmation", true, w.logSize() > before);
        }),
        new Case(R3_3, w -> {
            var client = Client.of(w.filled());
            List.of(OFF, THIRD).forEach(sql -> w.check(sql, OK, client.run(sql)));
            breakStorage(w);
            w.check("confirmation", "XSLA4", client.run("COMMIT"));
        }),
        new Case(R3_2, w -> {
            var confirmed = fillStorage(w);
            w.check("confirmed rows after the crash", "[[" + confirmed + "]]", w.afterStart(LARGE_COUNT));
        }),
        new Case(R3_2, w -> {
            var running = w.filled();
            var client = Client.of(running);
            var earlier = bytes(w.log());
            w.check("third row", OK, client.run(THIRD));
            leavePartialEntry(w, earlier);
            w.check("row behind the partial entry", OK, client.run("INSERT INTO T VALUES (4, 'd')"));
            w.stop(running);
            w.check("confirmed rows after the next start", "[[4]]", w.afterStart(COUNT));
        }),
        new Case(R3_2, w -> {
            var running = w.filled();
            var earlier = bytes(w.log());
            w.check("third row", OK, Client.of(running).run(THIRD));
            leavePartialEntry(w, earlier);
            w.stop(running);
            w.check("confirmed rows after a stop behind the partial entry", "[[3]]", w.afterStart(COUNT));
        }),
        new Case(R3_5, w -> {
            var statements = new ArrayList<>(List.of(T, LARGE));
            statements.addAll(largeRows(2));
            statements.add("INSERT INTO LARGE SELECT A.ID, A.V FROM LARGE A, LARGE B, LARGE C");
            statements.add(T_ROWS);
            w.check("full storage", List.of(STORAGE_FAILED, "ready"), w.withLittleStorage(statements));
            w.check("small rows confirmed after the rejection", TWO_ROWS, w.afterStart(ALL));
        }),
        new Case(R3_4, w -> {
            var running = w.filled();
            var client = Client.of(running);
            List.of(OFF, THIRD).forEach(sql -> w.check(sql, OK, client.run(sql)));
            var intact = breakStorage(w);
            w.check("confirmation", "XSLA4", client.run("COMMIT"));
            w.check("unit of work stays open", true, client.isWriter());
            w.check("its unfinished row", "[[3]]", client.run(COUNT));
            w.check("unconfirmed for others", "[[2]]", Client.of(running).run(COUNT));
            repairStorage(w, intact);
            w.check("confirmation after the repair", OK, client.run("COMMIT"));
            w.check("confirmed for others", "[[3]]", Client.of(running).run(COUNT));
        }),
        new Case(R3_5, w -> {
            var running = w.filled();
            var client = Client.of(running);
            List.of(OFF, THIRD).forEach(sql -> w.check(sql, OK, client.run(sql)));
            breakStorage(w);
            w.check("confirmation", "XSLA4", client.run("COMMIT"));
            w.check("database runs", true, running.database().isRunning());
            w.check("question of another session", TWO_ROWS, Client.of(running).run(ALL));
            w.check("undo", OK, client.run("ROLLBACK"));
            w.check("question after the undo", "[[2]]", client.run(COUNT));
        }),
        new Case(R4_1, w -> {
            var running = w.databases().startDatabase("memo").running();
            w.check("storage", false, running.database().hasStorage());
            w.check("statement", OK, Client.of(running).run(T));
            w.check("host storage", "nothing", w.fingerprint(w.place()));
        }),
        new Case(R4_2, w -> {
            var running = w.databases().startDatabase("memo").running();
            var client = Client.of(running);
            List.of(T, OFF, T_ROWS).forEach(sql -> w.check(sql, OK, client.run(sql)));
            w.check("before the confirmation", "[]", Client.of(running).run(ALL));
            w.check("confirmation", OK, client.run("COMMIT"));
            w.check("after the confirmation", TWO_ROWS, Client.of(running).run(ALL));
        }),
        new Case(R4_3, w -> {
            var running = w.databases().startDatabase("memo").running();
            var client = Client.of(running);
            w.check(T, OK, client.run(T));
            w.stop(running);
            w.check("running", false, running.database().isRunning());
            w.check("statement on the discarded database", NO_CONNECTION, client.run(ALL));
        }),
        new Case(R4_4, w -> {
            var running = w.databases().startDatabase("memo").running();
            w.check(T, OK, Client.of(running).run(T));
            w.stop(running);
            var again = w.databases().startDatabase("memo");
            w.check("note", "new", again.note().text());
            w.check("table of the discarded database", NO_TABLE, Client.of(again.running()).run(ALL));
        }),
        new Case(R5_1, w -> {
            var running = w.filled();
            var copy = w.folder().resolve("copy");
            w.databases().copyDatabase(running, copy);
            w.check("rows of the copy", TWO_ROWS, Client.of(w.databases().startDatabase(copy).running()).run(ALL));
        }),
        new Case(R5_2, w -> {
            var running = w.filled();
            var writer = Client.of(running);
            List.of(OFF, THIRD, "CREATE TABLE U (A INT)").forEach(sql -> w.check(sql, OK, writer.run(sql)));
            var copy = w.folder().resolve("copy");
            w.databases().copyDatabase(running, copy);
            var copied = Client.of(w.databases().startDatabase(copy).running());
            w.check("rows of the copy", TWO_ROWS, copied.run(ALL));
            w.check("unfinished table in the copy", NO_TABLE, copied.run("SELECT A FROM U"));
        }),
        new Case(R5_3, w -> {
            var running = w.filled();
            var writer = Client.of(running);
            List.of(OFF, THIRD).forEach(sql -> w.check(sql, OK, writer.run(sql)));
            var begin = System.nanoTime();
            w.databases().copyDatabase(running, w.folder().resolve("copy"));
            w.check("copy within 5 seconds", true, Duration.ofNanos(System.nanoTime() - begin).toSeconds() < 5);
            w.check("writer role stays with the unit of work", true, writer.isWriter());
        }),
        new Case(R5_4, w -> {
            var running = w.filled();
            var copy = w.folder().resolve("copy");
            w.databases().copyDatabase(running, copy);
            var started = w.databases().startDatabase(copy);
            w.check("note", "stopped in order", started.note().text());
            var copied = Client.of(started.running());
            w.check("row in the copy", OK, copied.run("INSERT INTO T VALUES (9, 'copy')"));
            w.check("row in the original", OK, Client.of(running).run(THIRD));
            w.check("copy", "[[1, a], [2, b], [9, copy]]", copied.run(ALL));
            w.check("original", "[[1, a], [2, b], [3, c]]", Client.of(running).run(ALL));
        }),
        new Case(R5_5, w -> {
            var running = w.databases().startDatabase("memo").running();
            List.of(T, T_ROWS).forEach(sql -> w.check(sql, OK, Client.of(running).run(sql)));
            w.databases().copyDatabase(running, w.place());
            var started = w.start().running();
            w.check("storage of the started copy", true, started.database().hasStorage());
            w.stop(started);
            w.check("rows after another start", TWO_ROWS, w.afterStart(ALL));
        }),
        new Case(R5_6, w -> {
            var running = w.filled();
            var taken = w.folder().resolve("taken");
            write(taken.resolve("mine.txt"), "mine".getBytes());
            var before = w.fingerprint(taken);
            w.check("copy to a place that holds something", "XSDF0", outcome(() -> copied(w, running, taken)));
            w.check("the place", before, w.fingerprint(taken));
            w.check("copy to a file", "XSDF0", outcome(() -> copied(w, running, taken.resolve("mine.txt"))));
        }),
        new Case(R5_8, w -> {
            w.stop(w.filled());
            write(w.place().resolve("copy.unfinished"), new byte[0]);
            w.check("start of an incomplete copy", DAMAGED, w.startOutcome(w.place()));
        }),
        new Case(R6_1, w -> {
            var running = w.filled();
            var client = Client.of(running);
            List.of(OFF, THIRD).forEach(sql -> w.check(sql, OK, client.run(sql)));
            w.stop(running);
            w.check("unfinished units of work", List.of(), running.work().open());
            w.check("statement in the undone unit of work", NO_CONNECTION, client.run(THIRD));
            w.check("writer role", Optional.empty(), running.work().writer());
            w.check("rows after the start", TWO_ROWS, w.afterStart(ALL));
        }),
        new Case(R6_2, w -> {
            var running = w.filled();
            var client = Client.of(running);
            List.of(OFF, "OPEN C SELECT ID FROM T FOR UPDATE").forEach(sql -> w.check(sql, OK, client.run(sql)));
            w.check("cursor before the stop", "[1]", client.run("STEP C"));
            w.stop(running);
            w.check("cursor after the stop", "42X30", client.run("STEP C"));
            w.check("unit of work of the session", false, client.isWriter());
        }),
        new Case(R6_3, w -> {
            var running = w.filled();
            w.stop(running);
            var before = w.fingerprint(w.place());
            w.check("second stop", OK, message(() -> w.stop(running)));
            w.check("host storage", before, w.fingerprint(w.place()));
        }),
        new Case(R6_4, w -> {
            var running = w.filled();
            var client = Client.of(running);
            w.stop(running);
            List.of(ALL, THIRD, "COMMIT", T).forEach(sql -> w.check(sql, NO_CONNECTION, client.run(sql)));
            w.check("new session on the stopped database", NO_CONNECTION, Client.of(running).run(ALL));
        }),
        new Case(R7_1, w -> {
            var running = w.filled();
            w.check("second application in this process", "XSDB6", outcome(() -> new Databases().startDatabase(w.place()).note().text()));
            w.stop(running);
            var other = w.other("HOLD");
            w.check("start while another process has it", "XSDB6", w.startOutcome(w.place()));
            w.ended(other);
            w.check("start after the other process ended", "recovered after a crash", w.startOutcome(w.place()));
        }),
        new Case(R7_2, w -> {
            w.stop(w.filled());
            var damaged = bytes(w.log());
            damaged[20] ^= 1;
            write(w.log(), damaged);
            w.check("start", DAMAGED, w.startOutcome(w.place()));
        }),
        new Case(R7_3, w -> {
            w.stop(w.filled());
            newerVersion(w);
            w.check("start", "XCW00", w.startOutcome(w.place()));
            w.check("message", "Unsupported upgrade from '99' to '1'.", message(w::start));
        }),
        new Case(R7_4, w -> {
            var running = w.filled();
            var file = w.folder().resolve("file");
            write(file, "x".getBytes());
            w.check("start below a file", "XBM0H", w.startOutcome(file.resolve("db")));
            w.check("copy below a file", "XBM0H", outcome(() -> copied(w, running, file.resolve("copy"))));
        }),
        new Case(R7_5, w -> {
            var foreign = w.folder().resolve("foreign");
            write(foreign.resolve("notes.txt"), "notes".getBytes());
            w.check("start in a folder of something else", "XBM0A", w.startOutcome(foreign));
            w.check("start at a file", "XBM0A", w.startOutcome(foreign.resolve("notes.txt")));
        }),
        new Case(R7_6, w -> {
            w.check("empty name", "ZDB02", outcome(() -> w.databases().startDatabase("").note().text()));
            w.check("blank name", "ZDB02", outcome(() -> w.databases().startDatabase("  ").note().text()));
        }),
        new Case(R7_7, w -> {
            var running = w.filled();
            w.check("second application", "Another instance of Derby may have already booted the database %s.".formatted(w.place()),
                    message(() -> new Databases().startDatabase(w.place())));
            w.stop(running);
            w.check("statement after the stop", "No current connection.", message(() -> Client.of(running).statement(ALL)));
        }),
        new Case(R7_8, w -> {
            w.stop(w.filled());
            var damaged = bytes(w.log());
            damaged[20] ^= 1;
            write(w.log(), damaged);
            w.check("damage", "The stored data at %s is damaged: the entry at byte 8 fails its checksum.".formatted(w.log()),
                    message(w::start));
            w.check("missing name", "A database without storage needs a name.", message(() -> w.databases().startDatabase("")));
        }),
        new Case(R7_9, w -> {
            var running = w.filled();
            var client = Client.of(running);
            w.check("large table", OK, client.run(LARGE));
            largeRows(20).forEach(sql -> w.check("large row", OK, client.run(sql)));
            w.stop(running);
            var before = w.fingerprint(w.place());
            w.check("start with too little storage", List.of("XBM0H"), w.withLittleStorage(List.of()));
            w.check("place after the rejected start", before, w.fingerprint(w.place()));
            w.check("rows after the next start", "[[20]]", w.afterStart(LARGE_COUNT));
        }),
        new Case(R7_9, w -> {
            w.stop(w.filled());
            var damaged = bytes(w.log());
            damaged[20] ^= 1;
            write(w.log(), damaged);
            var before = w.fingerprint(w.place());
            w.check("start of damaged data", DAMAGED, w.startOutcome(w.place()));
            w.check("damaged place", before, w.fingerprint(w.place()));
            newerVersion(w);
            var newer = w.fingerprint(w.place());
            w.check("start of a newer version", "XCW00", w.startOutcome(w.place()));
            w.check("place of the newer version", newer, w.fingerprint(w.place()));
            var foreign = w.folder().resolve("foreign");
            write(foreign.resolve("notes.txt"), "notes".getBytes());
            w.check("start in a folder of something else", "XBM0A", w.startOutcome(foreign));
            w.check("folder of something else", "notes.txt:" + Arrays.hashCode("notes".getBytes()), w.fingerprint(foreign));
        }),
        new Case(R8_1, w -> {
            var client = Client.of(w.filled());
            var before = w.logSize();
            var events = recorded(ConfirmationEvent.class, w.place().toString(), () -> client.run(THIRD));
            w.check("bytes", List.of((w.logSize() - before) + " success"), fields(events, "bytes", "outcome"));
        }),
        new Case(R8_2, w -> {
            var client = Client.of(w.filled());
            List.of(OFF, THIRD).forEach(sql -> w.check(sql, OK, client.run(sql)));
            breakStorage(w);
            var events = recorded(ConfirmationEvent.class, w.place().toString(), () -> w.check("confirmation", "XSLA4", client.run("COMMIT")));
            w.check("outcome", List.of("0 failed"), fields(events, "bytes", "outcome"));
        }),
        new Case(R8_3, w -> {
            w.check("new", List.of("new 0 0 success"), startEvents(w, w::filled));
            w.stop(w.start().running());
            var stopped = w.logSize();
            w.check("after a stop: state, start, table, rows and stop", List.of("stopped in order 5 %d success".formatted(stopped)),
                    startEvents(w, () -> w.stop(w.start().running())));
            w.crashed(THIRD);
            var crashed = w.logSize();
            w.check("after a crash: state, start and row", List.of("recovered after a crash 3 %d success".formatted(crashed)),
                    startEvents(w, w::start));
        }),
        new Case(R8_4, w -> {
            w.stop(w.filled());
            var damaged = bytes(w.log());
            damaged[20] ^= 1;
            write(w.log(), damaged);
            var events = recorded(StartEvent.class, w.place().toString(), () -> w.startOutcome(w.place()));
            w.check("damaged data", List.of("rejected ZDB01"), fields(events, "note", "outcome", "sqlState"));
        }),
        new Case(R8_5, w -> {
            var memory = "events-without-storage";
            Runnable withoutStorage = () -> List.of(T, T_ROWS).forEach(Client.of(w.databases().startDatabase(memory).running())::run);
            w.check("confirmation without storage", List.of(), recorded(ConfirmationEvent.class, memory, withoutStorage));
            w.check("start without storage", List.of(), recorded(StartEvent.class, memory + "-2",
                    () -> w.databases().startDatabase(memory + "-2")));
            var client = Client.of(w.filled());
            w.check("question", List.of(), recorded(ConfirmationEvent.class, w.place().toString(), () -> client.run(ALL)));
            w.check("second start", List.of(), startEvents(w, w::start));
        }),
        new Case(R9_1, w -> {
            w.check("with storage", List.of("1 2"), usage(w.place().toString(), w::filled, "tables", "rows"));
            var memory = "usage-without-storage";
            w.check("without storage", List.of("1 2"), usage(memory,
                    () -> List.of(T, T_ROWS).forEach(Client.of(w.databases().startDatabase(memory).running())::run), "tables", "rows"));
        }),
        new Case(R9_2, w -> {
            var running = w.filled();
            var place = w.place().toString();
            w.check("nothing open", List.of("0 0 0"), usage(place, () -> {}, "openUnits", "oldestUnitAge", "undoSteps"));
            var writer = Client.of(running);
            var reader = Client.of(running);
            var events = recorded(UsageEvent.class, place, () -> {
                List.of(OFF, THIRD, "INSERT INTO T VALUES (4, 'd')").forEach(writer::run);
                List.of(OFF, ALL).forEach(reader::run);
            });
            w.check("a writer and a reader", List.of("2 2 2"), fields(events, "rows", "openUnits", "undoSteps"));
            w.check("age", true, events.getFirst().getDuration("oldestUnitAge").isPositive());
            List.of(writer, reader).forEach(client -> client.run("COMMIT"));
            w.check("confirmed", List.of("4 0 0 0"), usage(place, () -> {}, "rows", "openUnits", "oldestUnitAge", "undoSteps"));
        }),
        new Case(R9_3, w -> {
            var running = w.filled();
            w.check("running", 1, recorded(UsageEvent.class, w.place().toString(), () -> {}).size());
            w.check("stopped", List.of(), recorded(UsageEvent.class, w.place().toString(), () -> w.stop(running)));
        }));
}

static List<String> usage(String database, Runnable work, String... names) {
    return fields(recorded(UsageEvent.class, database, work), names);
}

static List<String> startEvents(World w, Runnable work) {
    return fields(recorded(StartEvent.class, w.place().toString(), work), "note", "entries", "bytes", "outcome");
}

static String copied(World w, RunningDatabase running, Path place) {
    w.databases().copyDatabase(running, place);
    return OK;
}

/// Marks the stored database as written by version 99 of zdb.
static void newerVersion(World w) {
    var stored = bytes(w.log());
    stored[7] = 99;
    write(w.log(), stored);
}

void main() {
    for (var c : cases()) {
        c.scenario().accept(World.of(c.req()));
    }
}
