import module java.sql;
import static airhacks.zdb.jdbc.Requirement.Rn.*;
import airhacks.zdb.jdbc.Requirement.Rn;
import airhacks.zdb.jdbc.boundary.ZdbDriver;
import airhacks.zdb.recovery.boundary.Databases;
import airhacks.zdb.recovery.control.RunningDatabase;
import airhacks.zdb.recovery.control.RunningDatabases;
import airhacks.zdb.recovery.entity.Database;

static final String T = "CREATE TABLE T (ID INT NOT NULL PRIMARY KEY, NAME VARCHAR(10))";
static final String T_ROWS = "INSERT INTO T VALUES (1, 'a'), (2, 'b')";
static final String ALL = "SELECT ID, NAME FROM T ORDER BY ID";
static final String COUNT = "SELECT COUNT(*) FROM T";
static final String TWO_ROWS = "[[1, a], [2, b]]";
static final String CREATE = ";create=true";
static final String NOT_FOUND = "XJ004";
static final String NO_CONNECTION = "08003";
static final String NOT_SUPPORTED = "0A000";
static final String SYNTAX = "42X01";
static final String NO_SAVEPOINT = "3B001";
static final String DUPLICATE_KEY = "23505";
static final String NO_QUESTION_HERE = "X0Y79";
static final String EXISTING_DATABASE = "01J01";
static final String LOG = "zdb.log";
static final AtomicInteger NAMES = new AtomicInteger();

interface Request<T> {
    T answer() throws SQLException;
}

interface Action {
    void run() throws SQLException;
}

interface Scenario {
    void accept(World w) throws Exception;
}

/// What one case works with: a database without storage of its own name, a folder for a database at a place,
/// and the check that names the statement.
record World(Rn req, String name, Path folder, Map<String, Connection> connections) {

    static World of(Rn req) throws IOException {
        return new World(req, "jdbc-" + NAMES.incrementAndGet(), Files.createTempDirectory("zdb-jdbc-"), new HashMap<>());
    }

    String address() {
        return "jdbc:zdb:memory:" + name;
    }

    Path place() {
        return folder.resolve("db");
    }

    String placeAddress() {
        return "jdbc:zdb:" + place();
    }

    Optional<RunningDatabase> running() {
        return RunningDatabases.find(Database.named(name));
    }

    /// The connection of that name to the database without storage; the first one creates the database.
    Connection connection(String connection) throws SQLException {
        if (!connections.containsKey(connection)) {
            connections.put(connection, DriverManager.getConnection(address() + CREATE));
        }
        return connections.get(connection);
    }

    Connection a() throws SQLException {
        return connection("A");
    }

    Connection b() throws SQLException {
        return connection("B");
    }

    /// The answer of a statement of connection A in one line, or the SQL state of its rejection.
    String a(String statement, Object... values) {
        return outcome(() -> sent(a(), statement, values));
    }

    String b(String statement, Object... values) {
        return outcome(() -> sent(b(), statement, values));
    }

    /// A table T with two confirmed rows.
    void filled() {
        check(T, "0 rows", a(T));
        check(T_ROWS, "2 rows", a(T_ROWS));
    }

    void check(String subject, Object expected, Object actual) {
        assert expected.equals(actual) : "%s — %s — %s expected %s but was %s".formatted(req, req.statement(), subject, expected, actual);
    }

    /// Runs a second application on the place and returns when it ended.
    void otherApplication(String mode) throws IOException, InterruptedException {
        var command = List.of(ProcessHandle.current().info().command().orElse("java"), "-ea", "--source", "25",
                "--class-path", System.getProperty("java.class.path"), "test/JdbcApplication.java", mode, place().toString());
        var process = new ProcessBuilder(command).redirectErrorStream(true).start();
        check("the other application", "ready", String.valueOf(process.inputReader().readLine()));
        check("end of the other application", 0, process.waitFor());
    }
}

/// Rows for a question, the number of rows and the notes for any other statement.
static String sent(Connection connection, String statement, Object... values) throws SQLException {
    try (var prepared = connection.prepareStatement(statement)) {
        for (var mark = 1; mark <= values.length; mark++) {
            prepared.setObject(mark, values[mark - 1]);
        }
        if (prepared.execute()) {
            return shown(prepared.getResultSet());
        }
        var notes = notes(prepared.getWarnings());
        return prepared.getUpdateCount() + " rows" + (notes.isEmpty() ? "" : ", note " + notes);
    }
}

static String shown(ResultSet rows) throws SQLException {
    var shown = new ArrayList<List<Object>>();
    var columns = rows.getMetaData().getColumnCount();
    while (rows.next()) {
        var row = new ArrayList<Object>();
        for (var column = 1; column <= columns; column++) {
            row.add(rows.getObject(column));
        }
        shown.add(row);
    }
    return String.valueOf(shown);
}

static List<String> columnNames(ResultSet rows) throws SQLException {
    var names = new ArrayList<String>();
    for (var column = 1; column <= rows.getMetaData().getColumnCount(); column++) {
        names.add(rows.getMetaData().getColumnName(column));
    }
    return names;
}

static String notes(SQLWarning first) {
    return Stream.iterate(first, Objects::nonNull, SQLWarning::getNextWarning).map(SQLWarning::getSQLState)
            .collect(Collectors.joining(", "));
}

static String outcome(Request<String> request) {
    try {
        return request.answer();
    } catch (SQLException rejection) {
        return rejection.getSQLState();
    }
}

static String done(Action request) {
    return outcome(() -> {
        request.run();
        return "done";
    });
}

static String rejection(Action request) {
    try {
        request.run();
        return "no rejection";
    } catch (SQLException rejection) {
        return "%s %s: %s".formatted(rejection.getClass().getSimpleName(), rejection.getSQLState(), rejection.getMessage());
    }
}

static String connected(String address) {
    return outcome(() -> {
        try (var connection = DriverManager.getConnection(address)) {
            return "connected" + (connection.getWarnings() == null ? "" : ", note " + notes(connection.getWarnings()));
        }
    });
}

record Case(Rn req, Scenario scenario) {
}

static List<Case> cases() {
    return Stream.of(open(), address(), confirmation(), statements(), rows(), batches(), work(), savepoints(), description(),
            close(), unsupported(), end()).flatMap(List::stream).toList();
}

static List<Case> open() {
    return List.of(
        new Case(R1_1, w -> {
            w.check("running before the connection", false, w.running().isPresent());
            w.a();
            w.check("running after the connection", true, w.running().orElseThrow().database().isRunning());
        }),
        new Case(R1_2, w -> {
            w.check("first statement of the connection", "0 rows", w.a(T));
            w.check("question of the connection", "[]", w.a(ALL));
        }),
        new Case(R1_3, w -> {
            w.check("statement confirmation", true, w.a().getAutoCommit());
            w.check("current schema", "APP", w.a().getSchema());
            w.check("open units of work", List.of(), w.running().orElseThrow().work().open());
        }),
        new Case(R1_4, w -> {
            var started = new Databases().startDatabase(w.name()).running();
            w.check("connection without create", "connected", connected(w.address()));
            w.check("the database of the connection", started, w.running().orElseThrow());
        }),
        new Case(R1_5, w -> {
            w.filled();
            w.a().setAutoCommit(false);
            w.check("unconfirmed row of A", "1 rows", w.a("INSERT INTO T VALUES (3, 'c')"));
            w.check("A sees its row", "[[3]]", w.a(COUNT));
            w.check("B does not see it", "[[2]]", w.b(COUNT));
            w.check("B still confirms every statement", true, w.b().getAutoCommit());
        }),
        new Case(R1_6, w -> {
            w.check("connection with create", "connected", connected(w.address() + CREATE));
            w.check("database without storage", true, w.running().isPresent());
            w.check("connection with create at a place", "connected", connected(w.placeAddress() + CREATE));
            w.check("database at the place", true, Files.exists(w.place().resolve(LOG)));
        }),
        new Case(R1_7, w -> {
            w.filled();
            try (var second = DriverManager.getConnection(w.address() + CREATE)) {
                w.check("rows of the existing database", TWO_ROWS, outcome(() -> sent(second, ALL)));
            }
        }),
        new Case(R1_8, w -> {
            w.check("first connection with create", "connected", connected(w.address() + CREATE));
            w.check("second connection with create", "connected, note " + EXISTING_DATABASE, connected(w.address() + CREATE));
            w.check("connection without create", "connected", connected(w.address()));
            w.check("text of the note", "Database '%s' not created, connection made to existing database instead.".formatted(w.name()),
                    DriverManager.getConnection(w.address() + CREATE).getWarnings().getMessage());
        }),
        new Case(R1_9, w -> {
            w.check("database without storage", NOT_FOUND, connected(w.address()));
            w.check("database at a place", NOT_FOUND, connected(w.placeAddress()));
            w.check("error", "SQLException XJ004: Database '%s' not found.".formatted(w.name()),
                    rejection(() -> DriverManager.getConnection(w.address())));
        }),
        new Case(R1_10, w -> {
            w.check("rejected connection", NOT_FOUND, connected(w.placeAddress()));
            w.check("place after the rejection", false, Files.exists(w.place()));
            w.check("rejected connection without storage", NOT_FOUND, connected(w.address()));
            w.check("database without storage after the rejection", false, w.running().isPresent());
        }),
        new Case(R1_11, w -> {
            Files.createDirectories(w.place());
            Files.writeString(w.place().resolve("other.txt"), "not a database");
            w.check("place that holds something else", "XBM0A", connected(w.placeAddress() + CREATE));
        }));
}

static List<Case> address() {
    return List.of(
        new Case(R2_1, w -> {
            w.a();
            w.check("storage of the database", false, w.running().orElseThrow().database().hasStorage());
        }),
        new Case(R2_2, w -> {
            try (var connection = DriverManager.getConnection(w.placeAddress() + CREATE)) {
                var database = RunningDatabases.find(Database.at(w.place())).orElseThrow().database();
                w.check("place of the database", Optional.of(w.place().toAbsolutePath().normalize()), database.place());
            }
        }),
        new Case(R2_3, w -> {
            w.check("address with two attributes", "connected", connected(w.address() + ";create=true;territory=en_US"));
            w.check("name of the database", w.name(), String.valueOf(w.running().orElseThrow().database()));
        }),
        new Case(R2_4, w -> {
            var driver = new ZdbDriver();
            w.check("connection for Derby's prefix", true, driver.connect("jdbc:derby:memory:" + w.name() + CREATE, null) == null);
            w.check("accepted", false, driver.acceptsURL("jdbc:derby:memory:" + w.name()));
            w.check("database", false, w.running().isPresent());
        }),
        new Case(R2_5, w -> {
            w.check("no name and no place", NOT_FOUND, connected("jdbc:zdb:"));
            w.check("no name without storage", NOT_FOUND, connected("jdbc:zdb:memory:"));
            w.check("no name with create", "XJ041", connected("jdbc:zdb:memory:" + CREATE));
        }),
        new Case(R2_6, w -> {
            w.check("unknown attributes", "connected", connected(w.address() + ";user=me;password=secret" + CREATE));
            w.check("unknown attribute without create", NOT_FOUND, connected("jdbc:zdb:memory:other-" + w.name() + ";upgrade=true"));
        }),
        new Case(R2_7, w -> {
            w.filled();
            w.check("address with shutdown", "connected", connected(w.address() + ";shutdown=true"));
            w.check("database", true, w.running().orElseThrow().database().isRunning());
            w.check("rows after it", TWO_ROWS, w.a(ALL));
        }));
}

static List<Case> confirmation() {
    return List.of(
        new Case(R3_1, w -> {
            w.filled();
            w.a().setAutoCommit(false);
            w.check("choice", false, w.a().getAutoCommit());
            w.check("row", "1 rows", w.a("INSERT INTO T VALUES (3, 'c')"));
            w.check("B before the confirmation", "[[2]]", w.b(COUNT));
            w.a().setAutoCommit(true);
            w.check("B after the switch back, which confirms as transactions states", "[[3]]", w.b(COUNT));
            w.check("row with confirmation on", "1 rows", w.a("INSERT INTO T VALUES (4, 'd')"));
            w.check("B without a confirmation by A", "[[4]]", w.b(COUNT));
        }));
}

static List<Case> statements() {
    return List.of(
        new Case(R4_1, w -> {
            w.filled();
            w.a().setAutoCommit(false);
            w.check("row with values", "1 rows", w.a("INSERT INTO T VALUES (?, ?)", 3, "c"));
            w.check("question with a value", "[[3, c]]", w.a("SELECT ID, NAME FROM T WHERE ID = ?", 3));
            w.a().rollback();
            w.check("rows after the undo of the unit of work", TWO_ROWS, w.a(ALL));
            w.check("mark without a value", "07000", outcome(() -> {
                try (var prepared = w.a().prepareStatement("SELECT ID FROM T WHERE ID = ? AND NAME = ?")) {
                    prepared.setString(2, "a");
                    return shown(prepared.executeQuery());
                }
            }));
        }),
        new Case(R4_2, w -> {
            try (var statement = w.a().createStatement()) {
                w.check("a definition is no question", false, statement.execute(T));
                w.check("rows of a definition", 0, statement.getUpdateCount());
                w.check("rows of a change", 2, statement.executeUpdate(T_ROWS));
                w.check("a question", true, statement.execute(ALL));
                w.check("no number of rows for a question", -1, statement.getUpdateCount());
                w.check("column names", List.of("ID", "NAME"), columnNames(statement.getResultSet()));
                w.check("rows", TWO_ROWS, shown(statement.executeQuery(ALL)));
                w.check("a change as a question", "X0Y78", outcome(() -> shown(statement.executeQuery(T_ROWS))));
                w.check("a question as a change", NO_QUESTION_HERE, outcome(() -> statement.executeUpdate(ALL) + " rows"));
            }
        }),
        new Case(R4_3, w -> {
            w.filled();
            w.check("change that finds no row", "0 rows, note 02000", w.a("UPDATE T SET NAME = 'x' WHERE ID = 9"));
            w.check("change that finds a row", "1 rows", w.a("UPDATE T SET NAME = 'x' WHERE ID = 1"));
        }),
        new Case(R4_4, w -> {
            w.filled();
            w.check("no statement of the subset", "SQLSyntaxErrorException 42X01: Syntax error: EXPLAIN T.",
                    rejection(() -> sent(w.a(), "EXPLAIN T")));
            w.check("missing table", "42X05", w.a("SELECT A FROM MISSING"));
            w.check("duplicate key", "SQLIntegrityConstraintViolationException", rejection(() -> sent(w.a(), T_ROWS)).split(" ")[0]);
            w.check("more values than marks", "XCL13", w.a(COUNT, 1));
        }),
        new Case(R4_5, w -> {
            w.filled();
            w.a().setAutoCommit(false);
            w.check("row", "1 rows", w.a("INSERT INTO T VALUES (3, 'c')"));
            w.check("savepoint", "0 rows", w.a("SAVEPOINT S ON ROLLBACK RETAIN CURSORS"));
            w.check("second row", "1 rows", w.a("INSERT INTO T VALUES (4, 'd')"));
            w.check("undo to the savepoint", "0 rows", w.a("ROLLBACK TO SAVEPOINT S"));
            w.check("confirmation", "0 rows", w.a("COMMIT"));
            w.check("B after the confirmation", "[[3]]", w.b(COUNT));
            w.check("row after the confirmation", "1 rows", w.a("INSERT INTO T VALUES (5, 'e')"));
            w.check("undo", "0 rows", w.a("ROLLBACK"));
            w.check("rows after the undo", "[[3]]", w.a(COUNT));
            w.check("table lock", "0 rows", w.a("LOCK TABLE T IN EXCLUSIVE MODE"));
            w.check("isolation level that zdb has", "0 rows", w.a("SET ISOLATION CS"));
            w.check("isolation level that zdb does not have", NOT_SUPPORTED, w.a("SET ISOLATION RR"));
        }),
        new Case(R4_6, w -> {
            w.filled();
            w.a().setAutoCommit(false);
            try (var marking = w.a().createStatement()) {
                marking.setCursorName("C");
                var rows = marking.executeQuery("SELECT ID, NAME FROM T FOR UPDATE");
                w.check("first row of the cursor", true, rows.next());
                w.check("name of the cursor", "C", rows.getCursorName());
                w.check("change of the current row", "1 rows", w.a("UPDATE T SET NAME = 'x' WHERE CURRENT OF C"));
                w.check("second row of the cursor", true, rows.next());
                w.check("removal of the current row", "1 rows", w.a("DELETE FROM T WHERE CURRENT OF C"));
                w.check("end of the cursor", false, rows.next());
            }
            w.check("rows after the changes", "[[1, x]]", w.a(ALL));
        }));
}

static List<Case> rows() {
    return List.of(
        new Case(R5_1, w -> {
            w.check("table", "0 rows", w.a("CREATE TABLE V (N INT, T VARCHAR(5), P DECIMAL(5,2), D DATE, S TIMESTAMP, B BOOLEAN)"));
            w.check("row", "1 rows", w.a("INSERT INTO V VALUES (7, 'seven', 7.50, '2026-12-17', '2026-12-17 10:11:12', TRUE)"));
            w.check("row of missing values", "1 rows", w.a("INSERT INTO V VALUES (NULL, NULL, NULL, NULL, NULL, NULL)"));
            try (var statement = w.a().createStatement(); var rows = statement.executeQuery("SELECT N, T, P, D, S, B FROM V")) {
                w.check("value before the first step", "24000", outcome(() -> rows.getString(1)));
                w.check("first step", true, rows.next());
                w.check("whole number", 7, rows.getInt("N"));
                w.check("whole number as text", "7", rows.getString(1));
                w.check("text", "seven", rows.getString("t"));
                w.check("decimal number", new BigDecimal("7.50"), rows.getBigDecimal(3));
                w.check("date", java.sql.Date.valueOf("2026-12-17"), rows.getDate(4));
                w.check("date without a zone", LocalDate.of(2026, 12, 17), rows.getObject(4, LocalDate.class));
                w.check("timestamp", java.sql.Timestamp.valueOf("2026-12-17 10:11:12"), rows.getObject(5));
                w.check("choice", true, rows.getBoolean(6));
                w.check("column that the answer does not have", "S0022", outcome(() -> rows.getString("MISSING")));
                w.check("position that the answer does not have", "XCL14", outcome(() -> rows.getString(7)));
                w.check("second step", true, rows.next());
                w.check("missing number", 0, rows.getInt(1));
                w.check("missing value noticed", true, rows.wasNull());
                w.check("missing text", true, rows.getString(2) == null);
            }
        }),
        new Case(R5_2, w -> {
            w.check("table", "0 rows", w.a("CREATE TABLE N (I INT)"));
            try (var prepared = w.a().prepareStatement("INSERT INTO N VALUES (?)")) {
                for (var number = 1; number <= 500; number++) {
                    prepared.setInt(1, number);
                    prepared.executeUpdate();
                }
            }
            var expected = IntStream.rangeClosed(1, 500).mapToObj(number -> List.of((long) (501 - number))).toList();
            w.check("500 rows in the order of the question", String.valueOf(expected), w.a("SELECT I FROM N ORDER BY I DESC"));
        }),
        new Case(R5_3, w -> {
            w.filled();
            try (var statement = w.a().createStatement(); var rows = statement.executeQuery(ALL)) {
                w.check("first row", true, rows.next());
                w.check("second row", true, rows.next());
                w.check("step behind the last row", false, rows.next());
                w.check("one more step", false, rows.next());
                w.check("value behind the last row", "24000", outcome(() -> rows.getString(1)));
            }
        }),
        new Case(R5_4, w -> {
            w.check("table", "0 rows", w.a(T));
            try (var statement = w.a().createStatement(); var rows = statement.executeQuery(ALL)) {
                w.check("column names", List.of("ID", "NAME"), columnNames(rows));
                w.check("kinds of value", List.of(Types.BIGINT, Types.VARCHAR),
                        List.of(rows.getMetaData().getColumnType(1), rows.getMetaData().getColumnType(2)));
                w.check("first step", false, rows.next());
            }
        }));
}

static String batch(Connection connection, String... statements) throws SQLException {
    try (var statement = connection.createStatement()) {
        for (var entry : statements) {
            statement.addBatch(entry);
        }
        return Arrays.toString(statement.executeBatch());
    } catch (BatchUpdateException failure) {
        return "%s after %s".formatted(failure.getSQLState(), Arrays.toString(failure.getUpdateCounts()));
    }
}

static final String[] FAILING_BATCH = { "INSERT INTO T VALUES (3, 'c')", "INSERT INTO T VALUES (1, 'again')", "INSERT INTO T VALUES (4, 'd')" };

static List<Case> batches() {
    return List.of(
        new Case(R6_1, w -> {
            w.filled();
            w.check("a row and then its change", "[1, 1]",
                    batch(w.a(), "INSERT INTO T VALUES (3, 'c')", "UPDATE T SET NAME = 'changed' WHERE ID = 3"));
            w.check("the changed row", "[[3, changed]]", w.a("SELECT ID, NAME FROM T WHERE ID = 3"));
        }),
        new Case(R6_2, w -> {
            w.check("table", "0 rows", w.a("CREATE TABLE L (N INT GENERATED ALWAYS AS IDENTITY, NAME VARCHAR(10))"));
            try (var prepared = w.a().prepareStatement("INSERT INTO L (NAME) VALUES (?)")) {
                for (var name : List.of("first", "second", "third")) {
                    prepared.setString(1, name);
                    prepared.addBatch();
                }
                w.check("rows of each value set", "[1, 1, 1]", Arrays.toString(prepared.executeBatch()));
            }
            w.check("rows in the order of the value sets", "[[first], [second], [third]]", w.a("SELECT NAME FROM L ORDER BY N"));
        }),
        new Case(R6_3, w -> {
            w.filled();
            w.check("rows of each entry", "[1, 3, 0, 2]", batch(w.a(), "INSERT INTO T VALUES (3, 'c')", "UPDATE T SET NAME = 'x'",
                    "DELETE FROM T WHERE ID = 9", "DELETE FROM T WHERE ID > 1"));
        }),
        new Case(R6_4, w -> {
            w.filled();
            batch(w.a(), FAILING_BATCH);
            w.check("row of the entry behind the failed one", "[]", w.a("SELECT ID FROM T WHERE ID = 4"));
        }),
        new Case(R6_5, w -> {
            w.filled();
            w.check("failure with the rows of the earlier entry", DUPLICATE_KEY + " after [1]", batch(w.a(), FAILING_BATCH));
            w.check("failure of the first entry", DUPLICATE_KEY + " after []", batch(w.a(), "INSERT INTO T VALUES (1, 'again')"));
        }),
        new Case(R6_6, w -> {
            w.filled();
            batch(w.a(), FAILING_BATCH);
            w.check("the earlier entry, seen by B", "[[3, c]]", w.b("SELECT ID, NAME FROM T WHERE ID = 3"));
            w.a().rollback();
            w.check("the earlier entry after an undo", "[[3]]", w.a(COUNT));
        }),
        new Case(R6_7, w -> {
            w.filled();
            w.a().setAutoCommit(false);
            batch(w.a(), FAILING_BATCH);
            w.check("the earlier entry, seen by A", "[[3]]", w.a(COUNT));
            w.check("the earlier entry, seen by B", "[[2]]", w.b(COUNT));
            w.a().rollback();
            w.check("the earlier entry after an undo", "[[2]]", w.a(COUNT));
        }),
        new Case(R6_8, w -> {
            w.filled();
            w.check("batch with a question", NO_QUESTION_HERE + " after [1]", batch(w.a(), "INSERT INTO T VALUES (3, 'c')", ALL,
                    "INSERT INTO T VALUES (4, 'd')"));
            w.check("entry behind the question", "[]", w.a("SELECT ID FROM T WHERE ID = 4"));
        }),
        new Case(R6_9, w -> {
            w.filled();
            w.check("batch without an entry", "ZDB05", outcome(() -> batch(w.a())));
            w.check("error", "SQLException ZDB05: A batch needs at least one entry.", rejection(() -> batch(w.a())));
        }));
}

static List<Case> work() {
    return List.of(
        new Case(R7_1, w -> {
            w.filled();
            w.a().setAutoCommit(false);
            w.check("row", "1 rows", w.a("INSERT INTO T VALUES (3, 'c')"));
            w.check("B before the confirmation", "[[2]]", w.b(COUNT));
            w.a().commit();
            w.check("B after the confirmation", "[[3]]", w.b(COUNT));
            w.a().rollback();
            w.check("an undo after the confirmation", "[[3]]", w.a(COUNT));
        }),
        new Case(R7_2, w -> {
            w.filled();
            w.a().setAutoCommit(false);
            w.check("row", "1 rows", w.a("INSERT INTO T VALUES (3, 'c')"));
            w.a().rollback();
            w.check("rows after the undo", TWO_ROWS, w.a(ALL));
            w.a().commit();
            w.check("B after a confirmation of nothing", "[[2]]", w.b(COUNT));
        }));
}

static List<Case> savepoints() {
    return List.of(
        new Case(R8_1, w -> {
            w.filled();
            w.a().setAutoCommit(false);
            var named = w.a().setSavepoint("FIRST");
            w.check("name of the savepoint", "FIRST", named.getSavepointName());
            w.check("the same name again", "3B501", done(() -> w.a().setSavepoint("FIRST")));
            w.check("savepoint without a name", "done", done(() -> w.a().setSavepoint()));
            w.check("second savepoint without a name", "done", done(() -> w.a().setSavepoint()));
        }),
        new Case(R8_2, w -> {
            w.filled();
            w.a().setAutoCommit(false);
            var savepoint = w.a().setSavepoint("FIRST");
            w.a().releaseSavepoint(savepoint);
            w.check("undo to the released savepoint", NO_SAVEPOINT, done(() -> w.a().rollback(savepoint)));
            w.check("the name is free again", "done", done(() -> w.a().setSavepoint("FIRST")));
        }),
        new Case(R8_3, w -> {
            w.filled();
            w.a().setAutoCommit(false);
            w.check("row before the savepoint", "1 rows", w.a("INSERT INTO T VALUES (3, 'c')"));
            var savepoint = w.a().setSavepoint();
            w.check("row behind the savepoint", "1 rows", w.a("INSERT INTO T VALUES (4, 'd')"));
            w.a().rollback(savepoint);
            w.check("rows after the undo to the savepoint", "[[3]]", w.a(COUNT));
            w.a().commit();
            w.check("B after the confirmation", "[[3]]", w.b(COUNT));
        }),
        new Case(R8_4, w -> {
            w.filled();
            w.a().setAutoCommit(false);
            var savepoint = w.a().setSavepoint("FIRST");
            w.a().commit();
            w.check("release behind the end of the unit of work", NO_SAVEPOINT, done(() -> w.a().releaseSavepoint(savepoint)));
            w.check("error", "SQLException 3B001: SAVEPOINT, FIRST does not  exist or is not active in the current transaction.",
                    rejection(() -> w.a().rollback(savepoint)));
            w.check("reserved name", "42939", done(() -> w.a().setSavepoint("SYSTEM")));
        }));
}

static List<Case> description() {
    return List.of(
        new Case(R9_1, w -> {
            w.filled();
            w.check("index", "0 rows", w.a("CREATE INDEX BY_NAME ON T (NAME, ID)"));
            w.check("view", "0 rows", w.a("CREATE VIEW NAMES AS SELECT NAME FROM T"));
            var description = w.a().getMetaData();
            var tables = description.getTables(null, "APP", "%", null);
            w.check("columns for tables", List.of("TABLE_CAT", "TABLE_SCHEM", "TABLE_NAME", "TABLE_TYPE", "REMARKS", "TYPE_CAT",
                    "TYPE_SCHEM", "TYPE_NAME", "SELF_REFERENCING_COL_NAME", "REF_GENERATION"), columnNames(tables));
            w.check("tables of APP", "[[, APP, T, TABLE, , null, null, null, null, null], [, APP, NAMES, VIEW, , null, null, null, null, null]]",
                    shown(tables));
            w.check("views only", "[[, APP, NAMES, VIEW, , null, null, null, null, null]]",
                    shown(description.getTables(null, null, "N_MES", new String[] { "VIEW" })));
            var columns = description.getColumns(null, "APP", "T", "%");
            w.check("columns for columns", List.of("TABLE_CAT", "TABLE_SCHEM", "TABLE_NAME", "COLUMN_NAME", "DATA_TYPE", "TYPE_NAME",
                    "COLUMN_SIZE", "BUFFER_LENGTH", "DECIMAL_DIGITS", "NUM_PREC_RADIX", "NULLABLE", "REMARKS", "COLUMN_DEF",
                    "SQL_DATA_TYPE", "SQL_DATETIME_SUB", "CHAR_OCTET_LENGTH", "ORDINAL_POSITION", "IS_NULLABLE", "SCOPE_CATALOG",
                    "SCOPE_SCHEMA", "SCOPE_TABLE", "SOURCE_DATA_TYPE", "IS_AUTOINCREMENT", "IS_GENERATEDCOLUMN"), columnNames(columns));
            w.check("columns of T", "[[, APP, T, ID, 4, INTEGER, 10, null, 0, 10, 0, , null, null, null, null, 1, NO, null, null, null, null, NO, NO], "
                    + "[, APP, T, NAME, 12, VARCHAR, 10, null, null, null, 1, , null, null, null, 20, 2, YES, null, null, null, null, NO, NO]]",
                    shown(columns));
            var key = description.getPrimaryKeys(null, "APP", "T");
            w.check("columns for a primary key", List.of("TABLE_CAT", "TABLE_SCHEM", "TABLE_NAME", "COLUMN_NAME", "KEY_SEQ", "PK_NAME"),
                    columnNames(key));
            w.check("primary key of T", true, key.next());
            w.check("column of the primary key", "ID 1", key.getString("COLUMN_NAME") + " " + key.getInt("KEY_SEQ"));
            var index = description.getIndexInfo(null, "APP", "T", false, false);
            w.check("columns for indexes", List.of("TABLE_CAT", "TABLE_SCHEM", "TABLE_NAME", "NON_UNIQUE", "INDEX_QUALIFIER",
                    "INDEX_NAME", "TYPE", "ORDINAL_POSITION", "COLUMN_NAME", "ASC_OR_DESC", "CARDINALITY", "PAGES", "FILTER_CONDITION"),
                    columnNames(index));
            w.check("index of the primary key first", true, index.next());
            w.check("it has no shared values", false, index.getBoolean("NON_UNIQUE"));
            w.check("first column of the index", true, index.next());
            w.check("its facts", "true BY_NAME 3 1 NAME A", "%s %s %s %s %s %s".formatted(index.getBoolean(4), index.getString(6),
                    index.getInt(7), index.getInt(8), index.getString(9), index.getString(10)));
            w.check("second column of the index", true, index.next());
            w.check("its position and name", "2 ID", index.getInt(8) + " " + index.getString(9));
            w.check("schemas", "[[APP, null], [SYS, null]]", shown(description.getSchemas()));
            w.check("kinds of table", "[[SYNONYM], [SYSTEM TABLE], [TABLE], [VIEW]]", shown(description.getTableTypes()));
        }),
        new Case(R9_2, w -> {
            w.filled();
            var description = w.a().getMetaData();
            w.check("the built-in table of tables", "[[, SYS, SYSTABLES, SYSTEM TABLE, , null, null, null, null, null]]",
                    shown(description.getTables(null, "SYS", "SYSTABLES", null)));
            w.check("tables before a definition", "[[T]]", w.a("SELECT TABLENAME FROM SYS.SYSTABLES WHERE TABLETYPE = 'T'"));
            w.a().setAutoCommit(false);
            w.check("unconfirmed definition", "0 rows", w.a("CREATE TABLE LATER (A INT)"));
            w.check("built-in table within the unit of work", "[[LATER], [T]]",
                    w.a("SELECT TABLENAME FROM SYS.SYSTABLES WHERE TABLETYPE = 'T' ORDER BY TABLENAME"));
            var tables = description.getTables(null, "APP", null, new String[] { "TABLE" });
            w.check("the same tables in the description", true, tables.next() && tables.next() && !tables.next());
            w.a().rollback();
            w.check("description after the undo", true, description.getTables(null, "APP", "LATER", null).next() == false);
        }),
        new Case(R9_3, w -> {
            var description = w.a().getMetaData();
            w.check("stored logic", "SQLFeatureNotSupportedException 0A000: Feature not implemented: DatabaseMetaData.getProcedures.",
                    rejection(() -> description.getProcedures(null, null, null)));
            w.check("types of the application", NOT_SUPPORTED, done(() -> description.getUDTs(null, null, null, null)));
        }));
}

static List<Case> close() {
    return List.of(
        new Case(R10_1, w -> {
            w.filled();
            w.a().setAutoCommit(false);
            w.check("unconfirmed row", "1 rows", w.a("INSERT INTO T VALUES (3, 'c')"));
            w.a().close();
            w.check("rows after the close", TWO_ROWS, w.b(ALL));
            w.check("open units of work", List.of(), w.running().orElseThrow().work().open());
        }),
        new Case(R10_2, w -> {
            w.check("close", "done", done(() -> w.a().close()));
            w.check("closed", true, w.a().isClosed());
        }),
        new Case(R10_3, w -> {
            w.filled();
            w.a().close();
            w.check("second close", "done", done(() -> w.a().close()));
            w.check("rows after it", TWO_ROWS, w.b(ALL));
        }),
        new Case(R10_4, w -> {
            w.filled();
            var statement = w.a().createStatement();
            var rows = statement.executeQuery(ALL);
            w.a().close();
            w.check("new statement", "SQLNonTransientConnectionException 08003: No current connection.",
                    rejection(() -> w.a().createStatement()));
            w.check("statement of the closed connection", NO_CONNECTION, outcome(() -> shown(statement.executeQuery(ALL))));
            w.check("rows of the closed connection", NO_CONNECTION, outcome(() -> String.valueOf(rows.next())));
            w.check("choice of confirmation", NO_CONNECTION, done(() -> w.a().setAutoCommit(false)));
            w.check("confirmation", NO_CONNECTION, done(() -> w.a().commit()));
            w.check("description", NO_CONNECTION, done(() -> w.a().getMetaData()));
        }),
        new Case(R10_5, w -> {
            w.filled();
            var statement = w.a().createStatement();
            new Databases().stopDatabase(w.running().orElseThrow());
            w.check("statement after the stop", NO_CONNECTION, outcome(() -> shown(statement.executeQuery(ALL))));
            w.check("new statement after the stop", NO_CONNECTION, done(() -> w.a().createStatement()));
            w.check("closed", true, w.a().isClosed());
        }),
        new Case(R10_6, w -> {
            w.filled();
            w.b().close();
            w.check("A after the close of B", TWO_ROWS, w.a(ALL));
            w.check("A after a rejected statement", SYNTAX, w.a("EXPLAIN T"));
            w.check("open", false, w.a().isClosed());
            w.check("valid", true, w.a().isValid(0));
        }),
        new Case(R10_7, w -> {
            w.filled();
            w.a().close();
            w.check("database after the close of its last connection", true, w.running().orElseThrow().database().isRunning());
            w.check("rows for a new connection", TWO_ROWS, outcome(() -> sent(DriverManager.getConnection(w.address()), ALL)));
        }));
}

static List<Case> unsupported() {
    return List.of(
        new Case(R11_1, w -> {
            w.filled();
            w.check("stored logic", "SQLFeatureNotSupportedException 0A000: Feature not implemented: Connection.prepareCall.",
                    rejection(() -> w.a().prepareCall("CALL P()")));
            w.check("rows that step backwards", NOT_SUPPORTED,
                    done(() -> w.a().createStatement(ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_READ_ONLY)));
            try (var statement = w.a().createStatement(); var rows = statement.executeQuery(ALL)) {
                w.check("a step backwards", NOT_SUPPORTED, outcome(() -> String.valueOf(rows.previous())));
                w.check("the next step after it", true, rows.next());
            }
        }),
        new Case(R11_2, w -> {
            w.filled();
            w.check("request without functionality", NOT_SUPPORTED, done(() -> w.a().prepareCall("CALL P()")));
            w.check("closed", false, w.a().isClosed());
            w.check("rows after it", TWO_ROWS, w.a(ALL));
        }),
        new Case(R11_3, w -> {
            w.filled();
            w.a().setAutoCommit(false);
            w.check("unconfirmed row", "1 rows", w.a("INSERT INTO T VALUES (3, 'c')"));
            w.check("request without functionality", NOT_SUPPORTED, done(() -> w.a().createBlob()));
            w.check("A still sees its row", "[[3]]", w.a(COUNT));
            w.check("B still does not", "[[2]]", w.b(COUNT));
            w.a().commit();
            w.check("B after the confirmation", "[[3]]", w.b(COUNT));
        }));
}

static List<Case> end() {
    return List.of(
        new Case(R12_1, w -> {
            w.otherApplication("CONNECTED");
            var started = new Databases().startDatabase(w.place());
            w.check("how the database came up", "stopped in order", started.note().text());
            w.check("rows of the other application", TWO_ROWS, outcome(() -> sent(DriverManager.getConnection(w.placeAddress()), ALL)));
        }),
        new Case(R12_2, w -> {
            w.otherApplication("STARTED");
            w.check("how the database came up", "recovered after a crash", new Databases().startDatabase(w.place()).note().text());
        }));
}

void main() throws Exception {
    for (var c : cases()) {
        c.scenario().accept(World.of(c.req()));
    }
}
