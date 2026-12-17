import static airhacks.zdb.schema.Requirement.Rn.*;
import airhacks.zdb.recovery.boundary.Databases;
import airhacks.zdb.recovery.control.RunningDatabase;
import airhacks.zdb.schema.Requirement.Rn;
import airhacks.zdb.schema.boundary.SchemaStatements;
import airhacks.zdb.schema.control.BuiltInTables;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.schema.control.Rejection;
import airhacks.zdb.transactions.control.Session;
import airhacks.zdb.transactions.entity.UnitOfWork;

static final String OK = "OK";

record Fixture(Definitions definitions, SchemaStatements session, UnitOfWork unit) {

    static Fixture create() {
        var definitions = new Definitions();
        return new Fixture(definitions, new SchemaStatements(definitions), new UnitOfWork());
    }

    static Fixture of(RunningDatabase running) {
        return new Fixture(running.definitions(), new SchemaStatements(running.definitions()), new UnitOfWork());
    }

    /// What the built-in tables show of tables and their columns.
    List<Object> tablesAndColumns() {
        return List.of(values("SYSTABLES", "TABLENAME"), values("SYSCOLUMNS", "COLUMNNAME"));
    }

    Fixture laterSession() {
        return new Fixture(definitions, new SchemaStatements(definitions), unit);
    }

    Fixture laterSessionOf(UnitOfWork other) {
        return new Fixture(definitions, session, other);
    }

    void run(String sql) {
        var words = sql.strip().toUpperCase().split("\\s+");
        switch (words.length > 1 ? words[0] + " " + words[1] : words[0]) {
            case "UNDO" -> unit.undo();
            case "FINISH" -> unit.finish();
            case "CREATE SCHEMA" -> session.defineSchema(unit, sql);
            case "SET SCHEMA", "SET CURRENT" -> session.switchSchema(sql);
            case "DROP SCHEMA" -> session.removeSchema(unit, sql);
            case "CREATE TABLE" -> session.defineTable(unit, sql);
            case "ALTER TABLE" -> session.changeTable(unit, sql);
            case "RENAME TABLE" -> session.renameTable(unit, sql);
            case "RENAME COLUMN" -> session.renameColumn(unit, sql);
            case "RENAME INDEX" -> session.renameIndex(unit, sql);
            case "DROP TABLE" -> session.removeTable(unit, sql);
            case "CREATE INDEX", "CREATE UNIQUE" -> session.defineIndex(unit, sql);
            case "DROP INDEX" -> session.removeIndex(unit, sql);
            case "CREATE VIEW" -> session.defineView(unit, sql);
            case "DROP VIEW" -> session.removeView(unit, sql);
            case "CREATE SEQUENCE" -> session.defineSequence(unit, sql);
            case "DROP SEQUENCE" -> session.removeSequence(unit, sql);
            case "CREATE SYNONYM" -> session.defineSynonym(unit, sql);
            case "DROP SYNONYM" -> session.removeSynonym(unit, sql);
            case "DECLARE GLOBAL" -> session.declareTemporaryTable(sql);
            default -> throw new IllegalArgumentException("no operation for: " + sql);
        }
    }

    String outcome(String sql) {
        try {
            run(sql);
            return OK;
        } catch (Rejection rejection) {
            return rejection.sqlState();
        }
    }

    List<Object> systemTableIds() {
        return BuiltInTables.rows(definitions, "SYSTABLES").stream()
                .filter(row -> "S".equals(row.get(2)))
                .map(row -> row.get(0))
                .toList();
    }

    /// The values of the named columns in the rows that describe what the application defined.
    List<Object> values(String table, String... columns) {
        var all = BuiltInTables.columns(table);
        var systemTableIds = systemTableIds();
        return BuiltInTables.rows(definitions, table).stream()
                .filter(row -> !systemTableIds.contains(row.get(0)))
                .map(row -> columns.length == 1 ? row.get(all.indexOf(columns[0]))
                        : Stream.of(columns).map(column -> row.get(all.indexOf(column))).toList())
                .toList();
    }
}

record Step(String statement, String outcome, boolean inLaterSession) {
}

record Check(String subject, Function<Fixture, Object> actual, Object expected) {
}

record Case(Rn req, List<String> setup, List<Step> steps, List<Check> checks) {
}

static Step ok(String statement) {
    return new Step(statement, OK, false);
}

static Step rejected(String statement, String sqlState) {
    return new Step(statement, sqlState, false);
}

static Step rejectedInLaterSession(String statement, String sqlState) {
    return new Step(statement, sqlState, true);
}

static Check shows(String table, List<?> expected, String... columns) {
    return new Check(table + " " + List.of(columns), fixture -> fixture.values(table, columns), expected);
}

static Check check(String subject, Function<Fixture, Object> actual, Object expected) {
    return new Check(subject, actual, expected);
}

static final List<String> CONFIRMED = List.of("CREATE TABLE K (A INT)", "CREATE TABLE L (A INT)");
static final List<String> UNFINISHED = List.of("CREATE TABLE U (A INT)", "ALTER TABLE K ADD COLUMN B INT", "DROP TABLE L");
static final List<Object> ONLY_CONFIRMED = List.of(List.of("K", "L"), List.of("A", "A"));

static Path emptyPlace() {
    try {
        return Files.createTempDirectory("zdb-schema-").resolve("db");
    } catch (IOException failure) {
        throw new UncheckedIOException(failure);
    }
}

/// The application leaves a unit of work unfinished, stops the database, and starts it again.
static Object afterStop() {
    var place = emptyPlace();
    var databases = new Databases();
    var running = databases.startDatabase(place).running();
    var session = new Session(running.work());
    var fixture = Fixture.of(running);
    CONFIRMED.forEach(sql -> session.run(unit -> fixture.laterSessionOf(unit).run(sql)));
    session.chooseConfirmation(false);
    UNFINISHED.forEach(sql -> session.run(unit -> fixture.laterSessionOf(unit).run(sql)));
    databases.stopDatabase(running);
    return Fixture.of(databases.startDatabase(place).running()).tablesAndColumns();
}

/// Another application leaves a unit of work unfinished and ends without a stop; this application then starts the database.
static Object afterCrash() {
    var place = emptyPlace();
    var command = new ArrayList<>(List.of(ProcessHandle.current().info().command().orElse("java"), "-ea", "--source", "25",
            "--class-path", System.getProperty("java.class.path"), "test/OtherApplication.java", place.toString()));
    command.addAll(CONFIRMED);
    command.add("AUTOCOMMIT OFF");
    command.addAll(UNFINISHED);
    command.add("HALT");
    try {
        var process = new ProcessBuilder(command).redirectErrorStream(true).start();
        var said = process.inputReader().readLine();
        process.waitFor();
        return "ready".equals(said) ? Fixture.of(new Databases().startDatabase(place).running()).tablesAndColumns() : String.valueOf(said);
    } catch (IOException failure) {
        throw new UncheckedIOException(failure);
    } catch (InterruptedException _) {
        Thread.currentThread().interrupt();
        return "interrupted";
    }
}

record Stop(Rn req, String subject, Supplier<Object> actual, Object expected) {
}

static List<Stop> stops() {
    return List.of(
        new Stop(R11_2, "tables and columns after a stop and a start", () -> afterStop(), ONLY_CONFIRMED),
        new Stop(R11_2, "tables and columns after an end without a stop", () -> afterCrash(), ONLY_CONFIRMED));
}

void main() {
    for (var stop : stops()) {
        var actual = stop.actual().get();
        assert stop.expected().equals(actual) : "%s — %s — %s expected %s but was %s"
                .formatted(stop.req(), stop.req().statement(), stop.subject(), stop.expected(), actual);
    }
    for (var c : cases()) {
        var fixture = Fixture.create();
        c.setup().forEach(fixture::run);
        for (var step : c.steps()) {
            fixture = step.inLaterSession() ? fixture.laterSession() : fixture;
            var outcome = fixture.outcome(step.statement());
            assert step.outcome().equals(outcome) : "%s — %s — `%s` expected %s but was %s"
                    .formatted(c.req(), c.req().statement(), step.statement(), step.outcome(), outcome);
        }
        for (var check : c.checks()) {
            var actual = check.actual().apply(fixture);
            assert check.expected().equals(actual) : "%s — %s — %s expected %s but was %s"
                    .formatted(c.req(), c.req().statement(), check.subject(), check.expected(), actual);
        }
    }
}

static List<Case> cases() {
    return List.of(
        new Case(R11_1, List.of("CREATE TABLE K (A INT)", "CREATE INDEX I ON K (A)", "FINISH"),
            List.of(
                ok("CREATE SCHEMA S"),
                ok("CREATE TABLE S.T (A INT PRIMARY KEY)"),
                ok("CREATE VIEW V AS SELECT A FROM K"),
                ok("ALTER TABLE K ADD COLUMN B INT"),
                ok("RENAME COLUMN K.A TO Z"),
                ok("DROP INDEX I"),
                ok("CREATE SEQUENCE Q"),
                ok("DROP VIEW V"),
                ok("DROP TABLE K"),
                ok("UNDO"),
                ok("RENAME INDEX I TO J")),
            List.of(
                shows("SYSSCHEMAS", List.of("SYS", "APP"), "SCHEMANAME"),
                shows("SYSTABLES", List.of("K"), "TABLENAME"),
                shows("SYSCOLUMNS", List.of("A"), "COLUMNNAME"),
                shows("SYSCONSTRAINTS", List.of(), "CONSTRAINTNAME"),
                shows("SYSSEQUENCES", List.of(), "SEQUENCENAME"),
                shows("SYSVIEWS", List.of(), "VIEWDEFINITION"))));
}
