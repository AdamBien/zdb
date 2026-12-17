import static airhacks.zdb.schema.control.Rejection.Reason.DAMAGED_DATA;
import static airhacks.zdb.schema.control.Rejection.Reason.STORAGE_FAILED;
import static airhacks.zdb.transactions.Requirement.Rn.*;
import airhacks.zdb.query.boundary.QueryStatements;
import airhacks.zdb.rows.control.StoredRows;
import airhacks.zdb.schema.boundary.SchemaStatements;
import airhacks.zdb.schema.control.BuiltInTables;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.transactions.Requirement.Rn;
import airhacks.zdb.transactions.boundary.TransactionStatements;
import airhacks.zdb.transactions.control.Rejection;
import airhacks.zdb.transactions.control.RunningWork;
import airhacks.zdb.transactions.control.Session;
import airhacks.zdb.transactions.control.WorkTables;
import airhacks.zdb.transactions.entity.UnitOfWork;

static final String OK = "OK";
static final String OFF = "AUTOCOMMIT OFF";
static final String T = "CREATE TABLE T (A INT)";
static final String U = "CREATE TABLE U (A INT)";
static final String S = "SAVEPOINT S ON ROLLBACK RETAIN CURSORS";
static final String TO_S = "ROLLBACK TO SAVEPOINT S";
static final String NO_SAVEPOINT = "3B001";
static final String LOCK_TIMEOUT = "40XL1";
static final String NOT_SUPPORTED = "0A000";
static final String SYNTAX = "42X01";
static final Duration STILL_WAITING = Duration.ofMillis(300);

record Client(Session session, TransactionStatements transactions, SchemaStatements schema, QueryStatements query) {

    static Client of(Database database) {
        var session = new Session(database.work());
        return new Client(session, new TransactionStatements(session, database.definitions()), new SchemaStatements(database.definitions()),
                new QueryStatements(session, database.definitions(), new StoredRows()));
    }

    void run(String sql) {
        var words = sql.strip().toUpperCase().split("\\s+");
        switch (words[0]) {
            case "AUTOCOMMIT" -> transactions.chooseConfirmation(sql);
            case "SAVEPOINT" -> transactions.setSavepoint(sql);
            case "RELEASE" -> transactions.releaseSavepoint(sql);
            case "LOCK" -> transactions.lockTable(sql);
            case "COMMIT" -> transactions.confirmWork(sql);
            case "ROLLBACK" -> rollback(sql);
            case "SET" -> transactions.chooseIsolation(sql);
            case "CREATE" -> session.run(unit -> schema.defineTable(unit, sql));
            case "DROP" -> session.run(unit -> schema.removeTable(unit, sql));
            case "END" -> session.end();
            case "SELECT" -> query.askQuestion(sql);
            default -> throw new IllegalArgumentException("no operation for: " + sql);
        }
    }

    void rollback(String sql) {
        if (sql.toUpperCase().contains("SAVEPOINT")) {
            transactions.undoToSavepoint(sql);
            return;
        }
        transactions.undoWork(sql);
    }

    String outcome(String sql) {
        try {
            run(sql);
            return OK;
        } catch (Rejection rejection) {
            return rejection.sqlState();
        } catch (airhacks.zdb.schema.control.Rejection rejection) {
            return rejection.sqlState();
        }
    }
}

record Database(Definitions definitions, RunningWork work, Map<String, Client> clients, Map<String, Future<String>> waiting,
        List<Object> handedOver) {

    static Database withWaitLimit(Duration waitLimit) {
        return new Database(new Definitions(), new RunningWork(waitLimit), new HashMap<>(), new HashMap<>(), new ArrayList<>());
    }

    Client client(String name) {
        return clients.computeIfAbsent(name, _ -> Client.of(this));
    }

    /// The question "which tables exist", asked as a statement of the client's session.
    List<Object> tablesSeenBy(String client) {
        return client(client).session().ask(this::tableNames);
    }

    List<Object> tableNames(UnitOfWork unit) {
        var columns = BuiltInTables.columns("SYSTABLES");
        return BuiltInTables.rows(definitions.seenBy(unit), "SYSTABLES").stream()
                .filter(row -> "T".equals(row.get(columns.indexOf("TABLETYPE"))))
                .map(row -> row.get(columns.indexOf("TABLENAME")))
                .toList();
    }

    /// Stands in for `recovery`: notes the tables of each unit of work that the BC hands over, and what others see at that moment.
    boolean recoveryKeeps() {
        work.keepChangesIn(this::handOver);
        return true;
    }

    void handOver(UnitOfWork unit) {
        handedOver.add(List.of(tableNames(unit), tableNames(null)));
    }

    /// Stands in for `recovery` that cannot make changes durable and states the rejection.
    boolean recoveryRejects(airhacks.zdb.schema.control.Rejection.Reason reason) {
        work.keepChangesIn(unit -> rejectChanges(unit, reason));
        return true;
    }

    /// As `recovery` does, the stand-in has nothing to keep for a unit of work without changes.
    static void rejectChanges(UnitOfWork unit, airhacks.zdb.schema.control.Rejection.Reason reason) {
        if (unit.holdsWriterRole()) {
            throw reason.of("storage", "full");
        }
    }

    boolean hasOpenUnit(String client) {
        return client(client).session().unit().isPresent();
    }

    boolean isWriter(String client) {
        return client(client).session().unit().map(UnitOfWork::holdsWriterRole).orElse(false);
    }

    List<List<Object>> shown(String table, String... columns) {
        var all = WorkTables.columns(table);
        return WorkTables.rows(work, table).stream()
                .map(row -> Stream.of(columns).map(column -> row.get(all.indexOf(column))).toList())
                .toList();
    }
}

sealed interface Step {
}

record Run(String client, String statement, String outcome) implements Step {
}

/// The statement must still wait after 300 ms.
record Waits(String client, String statement) implements Step {
}

/// The statement that waited must end with the outcome.
record Ends(String client, String outcome) implements Step {
}

record Check(String subject, Function<Database, Object> actual, Object expected) implements Step {
}

record Case(Rn req, Duration waitLimit, List<Step> steps) {

    Case(Rn req, Step... steps) {
        this(req, RunningWork.DEFAULT_WAIT_LIMIT, List.of(steps));
    }

    static Case withWaitLimit(Rn req, int seconds, Step... steps) {
        return new Case(req, Duration.ofSeconds(seconds), List.of(steps));
    }
}

static Step a(String statement) {
    return new Run("A", statement, OK);
}

static Step b(String statement) {
    return new Run("B", statement, OK);
}

static Step aRejected(String statement, String sqlState) {
    return new Run("A", statement, sqlState);
}

static Step bRejected(String statement, String sqlState) {
    return new Run("B", statement, sqlState);
}

static Step bWaits(String statement) {
    return new Waits("B", statement);
}

static Step bEnds(String outcome) {
    return new Ends("B", outcome);
}

static Step sees(String client, Object... tables) {
    return new Check("tables seen by " + client, database -> database.tablesSeenBy(client), List.of(tables));
}

static Step openUnit(String client, boolean expected) {
    return new Check("open unit of work of " + client, database -> database.hasOpenUnit(client), expected);
}

static Step writer(String client, boolean expected) {
    return new Check("writer role of " + client, database -> database.isWriter(client), expected);
}

static Step recoveryKeeps() {
    return new Check("recovery keeps changes", Database::recoveryKeeps, true);
}

static Step recoveryRejects(airhacks.zdb.schema.control.Rejection.Reason reason) {
    return new Check("recovery rejects with " + reason, database -> database.recoveryRejects(reason), true);
}

static Step handedOver(List<?>... handOvers) {
    return new Check("changes handed to recovery, and what others saw then", Database::handedOver, List.of(handOvers));
}

static Step locks(List<?>... rows) {
    return new Check("locks", database -> database.shown(WorkTables.LOCKS, "TYPE", "MODE", "TABLENAME", "STATE"), List.of(rows));
}

static Step unitsOfWork(List<?>... rows) {
    return new Check("units of work", database -> database.shown(WorkTables.UNITS_OF_WORK, "TYPE", "STATUS"), List.of(rows));
}

static Step waitLimit(String configured, Object expected) {
    return new Check("wait limit configured as " + configured, _ -> configuredWaitLimit(configured), expected);
}

static Step start(String configured, Object expected) {
    return new Check("start with wait limit " + configured, _ -> configuredStart(configured), expected);
}

static void configure(String waitLimit) {
    if (waitLimit == null) {
        System.clearProperty(RunningWork.WAIT_LIMIT_KEY);
        return;
    }
    System.setProperty(RunningWork.WAIT_LIMIT_KEY, waitLimit);
}

static Object configuredWaitLimit(String configured) {
    configure(configured);
    return RunningWork.configured().waitLimit();
}

/// What the application gets when it starts zdb: a session, or the rejection.
static Object configuredStart(String configured) {
    configure(configured);
    try {
        new Session(RunningWork.configured());
        return "session";
    } catch (Rejection rejection) {
        return rejection.toString();
    }
}

static List<Object> row(Object... values) {
    return Arrays.asList(values);
}

void main() throws Exception {
    try (var threads = Executors.newCachedThreadPool()) {
        for (var c : cases()) {
            var database = Database.withWaitLimit(c.waitLimit());
            for (var step : c.steps()) {
                verify(c, step, database, threads);
            }
        }
    }
}

static void verify(Case c, Step step, Database database, ExecutorService threads) throws Exception {
    switch (step) {
        case Run run -> {
            var outcome = database.client(run.client()).outcome(run.statement());
            assert run.outcome().equals(outcome) : failure(c, "%s: `%s`".formatted(run.client(), run.statement()), run.outcome(), outcome);
        }
        case Waits waits -> {
            var client = database.client(waits.client());
            var future = threads.submit(() -> client.outcome(waits.statement()));
            database.waiting().put(waits.client(), future);
            assert stillWaits(future) : failure(c, "%s: `%s`".formatted(waits.client(), waits.statement()), "a wait", "an answer");
        }
        case Ends ends -> {
            var outcome = database.waiting().get(ends.client()).get(5, TimeUnit.SECONDS);
            assert ends.outcome().equals(outcome) : failure(c, "statement of %s that waited".formatted(ends.client()), ends.outcome(), outcome);
        }
        case Check check -> {
            var actual = check.actual().apply(database);
            assert check.expected().equals(actual) : failure(c, check.subject(), check.expected(), actual);
        }
    }
}

static boolean stillWaits(Future<String> future) throws Exception {
    try {
        future.get(STILL_WAITING.toMillis(), TimeUnit.MILLISECONDS);
        return false;
    } catch (TimeoutException _) {
        return true;
    }
}

static String failure(Case c, String subject, Object expected, Object actual) {
    return "%s — %s — %s expected %s but was %s".formatted(c.req(), c.req().statement(), subject, expected, actual);
}

static List<Case> cases() {
    return Stream.of(unitOfWork(), confirmation(), confirmWork(), undoWork(), savepoints(), writerRole(), questions(),
            lockTable(), isolation(), workTables()).flatMap(List::stream).toList();
}

static List<Case> unitOfWork() {
    return List.of(
        new Case(R1_1, a(OFF), openUnit("A", false), a(T), openUnit("A", true)),
        new Case(R1_2, a(OFF), a(T), a(U), a("ROLLBACK"), sees("A")),
        new Case(R1_3, a(OFF), a(T), sees("A", "T")),
        new Case(R1_4, a(OFF), a(T), aRejected(T, "X0Y32"), sees("A", "T"), openUnit("A", true)),
        new Case(R1_5, a(OFF), a(T), a("END SESSION"), sees("B"), b(T)));
}

static List<Case> confirmation() {
    return List.of(
        new Case(R2_1, a(T), openUnit("A", false), sees("B", "T")),
        new Case(R2_2, a("AUTOCOMMIT ON"), a(T), a("ROLLBACK"), sees("A", "T")),
        new Case(R2_3, a(OFF), a(T), a(U), openUnit("A", true), sees("B"), a("COMMIT"), sees("B", "T", "U")),
        new Case(R2_4, a(OFF), a("AUTOCOMMIT ON"), a(T), openUnit("A", false), sees("B", "T")),
        new Case(R2_5, aRejected("AUTOCOMMIT MAYBE", SYNTAX), aRejected("AUTOCOMMIT", SYNTAX)));
}

static List<Case> confirmWork() {
    return List.of(
        new Case(R3_1, a(OFF), a(T), a(U), sees("B"), a("COMMIT"), sees("B", "T", "U")),
        new Case(R3_2, recoveryKeeps(), a(OFF), a(T), a(U), handedOver(), a("COMMIT"),
            handedOver(List.of(List.of("T", "U"), List.of())), a("COMMIT"), handedOver(List.of(List.of("T", "U"), List.of()))),
        new Case(R3_3, a(OFF), a(T), a("COMMIT"), openUnit("A", false), b(U)),
        new Case(R3_4, a(OFF), a(T), recoveryRejects(STORAGE_FAILED), aRejected("COMMIT", "XSLA4"), openUnit("A", true),
            writer("A", true), sees("A", "T"), sees("B"), recoveryKeeps(), a("COMMIT"), openUnit("A", false), sees("B", "T")),
        new Case(R3_5, a(OFF), a(T), recoveryRejects(STORAGE_FAILED), aRejected("COMMIT", "XSLA4"),
            recoveryRejects(DAMAGED_DATA), aRejected("COMMIT", "ZDB01"), aRejected("AUTOCOMMIT ON", "ZDB01"), aRejected(U, "ZDB01"), sees("B")),
        new Case(R3_6, a(OFF), a(S), openUnit("A", true), a("COMMIT"), openUnit("A", false), sees("B")),
        new Case(R3_7, a(T), a(OFF), a("COMMIT"), a("COMMIT WORK"), openUnit("A", false), sees("B", "T")));
}

static List<Case> undoWork() {
    return List.of(
        new Case(R4_1, a(T), a(OFF), a(U), a("DROP TABLE T"), a("ROLLBACK"), sees("A", "T")),
        new Case(R4_2, a(OFF), a(T), a("ROLLBACK"), openUnit("A", false), b(T)),
        new Case(R4_3, a(T), a(OFF), a("ROLLBACK"), a("ROLLBACK WORK"), openUnit("A", false), sees("B", "T")));
}

static List<Case> savepoints() {
    return List.of(
        new Case(R5_1, a(OFF), a(S), a(TO_S), a("RELEASE SAVEPOINT S")),
        new Case(R5_2, a(OFF), a(T), a(S), a(U), a("DROP TABLE T"), a(TO_S), sees("A", "T")),
        new Case(R5_3, a(OFF), a(T), a(S), a(U), a(TO_S), a("COMMIT"), sees("B", "T")),
        new Case(R5_4, a(OFF), a(S), a("SAVEPOINT S2 ON ROLLBACK RETAIN CURSORS"), a(TO_S),
            aRejected("RELEASE SAVEPOINT S2", NO_SAVEPOINT), a(TO_S)),
        new Case(R5_5, a(OFF), a(S), a(T), a("RELEASE SAVEPOINT S"), aRejected(TO_S, NO_SAVEPOINT), sees("A", "T")),
        new Case(R5_6, a(OFF), a(S), a("COMMIT"), aRejected(TO_S, NO_SAVEPOINT), a(S), a("ROLLBACK"),
            aRejected("RELEASE SAVEPOINT S", NO_SAVEPOINT)),
        new Case(R5_7, a(OFF), aRejected("ROLLBACK TO SAVEPOINT NOPE", NO_SAVEPOINT),
            aRejected("RELEASE SAVEPOINT NOPE", NO_SAVEPOINT)),
        new Case(R5_8, a(OFF), a(S), aRejected(S, "3B501"),
            aRejected("SAVEPOINT SYSTEM ON ROLLBACK RETAIN CURSORS", "42939"),
            aRejected("SAVEPOINT Q", SYNTAX),
            aRejected("SAVEPOINT Q ON ROLLBACK RETAIN LOCKS", SYNTAX)));
}

static List<Case> writerRole() {
    return List.of(
        new Case(R6_1, a(OFF), a(S), writer("A", false), a(T), writer("A", true)),
        new Case(R6_2, a(OFF), a(T), bWaits(U), a("COMMIT"), bEnds(OK), sees("A", "T", "U")),
        new Case(R6_3, a(OFF), b(OFF), a(T), a("ROLLBACK"), b(U), writer("B", true), writer("A", false)),
        Case.withWaitLimit(R6_4, 1, a(OFF), a(T), bRejected(U, LOCK_TIMEOUT)),
        Case.withWaitLimit(R6_5, 1, a(OFF), b(OFF), b(S), a(T), bRejected(U, LOCK_TIMEOUT), openUnit("B", true),
            a("COMMIT"), b(TO_S), b(U)),
        new Case(R6_6, waitLimit(null, Duration.ofSeconds(60))),
        new Case(R6_7, waitLimit("5", Duration.ofSeconds(5))),
        new Case(R6_8, start("5", "session"),
            start("0", "ERROR XCY00: Invalid value for property 'zdb.wait.limit'='0'."),
            start("-1", "ERROR XCY00: Invalid value for property 'zdb.wait.limit'='-1'."),
            start("1.5", "ERROR XCY00: Invalid value for property 'zdb.wait.limit'='1.5'.")),
        new Case(R6_9, start("soon", "ERROR XCY00: Invalid value for property 'zdb.wait.limit'='soon'.")));
}

static List<Case> questions() {
    return List.of(
        Case.withWaitLimit(R7_1, 1, a(T), a(OFF), a(U), writer("A", true), sees("B", "T")),
        new Case(R7_2, a(T), a(OFF), a(U), a("DROP TABLE T"), sees("B", "T"), sees("A", "U")),
        new Case(R7_3, a(OFF), b(OFF), sees("B"), a(T), sees("B"), a("COMMIT"), sees("B", "T")));
}

static List<Case> lockTable() {
    return List.of(
        new Case(R8_1, a(T), a(OFF), a("LOCK TABLE T IN EXCLUSIVE MODE"), writer("A", true), bWaits(U), a("COMMIT"), bEnds(OK)),
        new Case(R8_2, a(T), a(OFF), a("LOCK TABLE T IN SHARE MODE"), writer("A", false), b(U), sees("A", "T", "U")),
        new Case(R8_3, a(T), a(OFF), a("SELECT A FROM T"), writer("A", false), a("SELECT A FROM T FOR UPDATE"), writer("A", true),
            bWaits(U), a("COMMIT"), bEnds(OK)),
        new Case(R8_4, a(OFF), aRejected("LOCK TABLE NOPE IN EXCLUSIVE MODE", "42X05"), writer("A", false),
            aRejected("LOCK TABLE NOPE IN SHARE MODE", "42X05"), aRejected("LOCK TABLE NOPE.T IN SHARE MODE", "42Y07"),
            a(T), a("LOCK TABLE APP.T IN EXCLUSIVE MODE")));
}

static List<Case> isolation() {
    return List.of(
        new Case(R9_1, a("SET ISOLATION CS"), a("SET CURRENT ISOLATION = READ COMMITTED"), a("SET ISOLATION CURSOR STABILITY"),
            a("SET ISOLATION=read committed")),
        new Case(R9_2, aRejected("SET ISOLATION UR", NOT_SUPPORTED), aRejected("SET ISOLATION RS", NOT_SUPPORTED),
            aRejected("SET ISOLATION RR", NOT_SUPPORTED), aRejected("SET ISOLATION SERIALIZABLE", NOT_SUPPORTED),
            aRejected("SET CURRENT ISOLATION = REPEATABLE READ", NOT_SUPPORTED),
            aRejected("SET ISOLATION DIRTY READ", NOT_SUPPORTED),
            aRejected("SET ISOLATION READ UNCOMMITTED", NOT_SUPPORTED)));
}

static List<Case> workTables() {
    return List.of(
        new Case(R10_1, a(OFF), locks(), a(T), locks(row("DATABASE", "X", null, "GRANT")), a("COMMIT"), locks()),
        new Case(R10_2, a(T), a(OFF), a("LOCK TABLE T IN EXCLUSIVE MODE"),
            locks(row("DATABASE", "X", null, "GRANT"), row("TABLE", "X", "T", "GRANT")), a("ROLLBACK"), locks()),
        new Case(R10_3, a(T), a(OFF), a("LOCK TABLE T IN SHARE MODE"), openUnit("A", true), locks()),
        new Case(R10_4, a(OFF), unitsOfWork(), a(S), unitsOfWork(row("UserTransaction", "IDLE")), b(OFF), b(T),
            unitsOfWork(row("UserTransaction", "IDLE"), row("UserTransaction", "ACTIVE")), a("COMMIT"), b("COMMIT"),
            unitsOfWork()));
}
