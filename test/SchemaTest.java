import static airhacks.zdb.schema.Requirement.Rn.*;
import airhacks.zdb.schema.Requirement.Rn;
import airhacks.zdb.schema.boundary.SchemaStatements;
import airhacks.zdb.schema.control.BuiltInTables;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.schema.control.Rejection;
import airhacks.zdb.transactions.entity.UnitOfWork;

static final String OK = "OK";

record Fixture(Definitions definitions, SchemaStatements session, UnitOfWork unit) {

    static Fixture create() {
        var definitions = new Definitions();
        return new Fixture(definitions, new SchemaStatements(definitions), new UnitOfWork());
    }

    Fixture laterSession() {
        return new Fixture(definitions, new SchemaStatements(definitions), unit);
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

void main() {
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

static Check tablesOf(String schema, List<String> expected) {
    return check("tables of " + schema,
            fixture -> List.copyOf(fixture.definitions().schema(schema).tables().keySet()), expected);
}

static List<Case> cases() {
    return List.of(
        new Case(R7_1, List.of(),
            List.of(ok("CREATE SCHEMA S")),
            List.of(shows("SYSSCHEMAS", List.of("SYS", "APP", "S"), "SCHEMANAME"))),
        new Case(R7_2, List.of("CREATE SCHEMA S"),
            List.of(ok("SET SCHEMA S"), ok("CREATE TABLE T (A INT)"), ok("SET CURRENT SCHEMA = APP"), ok("CREATE TABLE U (A INT)")),
            List.of(tablesOf("S", List.of("T")), tablesOf("APP", List.of("U")))),
        new Case(R7_3, List.of(),
            List.of(ok("CREATE TABLE T (A INT)"), ok("CREATE TABLE S.U (A INT)")),
            List.of(tablesOf("APP", List.of("T")), tablesOf("S", List.of("U")))),
        new Case(R7_4, List.of("CREATE SCHEMA S"),
            List.of(ok("DROP SCHEMA S RESTRICT")),
            List.of(shows("SYSSCHEMAS", List.of("SYS", "APP"), "SCHEMANAME"))),
        new Case(R7_5, List.of("CREATE SCHEMA S"),
            List.of(
                rejected("CREATE SCHEMA S", "X0Y68"),
                rejected("CREATE SCHEMA APP", "X0Y68"),
                rejected("CREATE SCHEMA SYSNO", "42939")),
            List.of(shows("SYSSCHEMAS", List.of("SYS", "APP", "S"), "SCHEMANAME"))),
        new Case(R7_6, List.of(),
            List.of(rejected("SET SCHEMA NOPE", "42Y07"), rejected("DROP SCHEMA NOPE RESTRICT", "42Y07"),
                ok("CREATE TABLE T (A INT)")),
            List.of(tablesOf("APP", List.of("T")))),
        new Case(R7_7, List.of("CREATE TABLE S.T (A INT)"),
            List.of(rejected("DROP SCHEMA S RESTRICT", "X0Y54"), rejected("DROP SCHEMA SYS RESTRICT", "42Y67")),
            List.of(shows("SYSSCHEMAS", List.of("SYS", "APP", "S"), "SCHEMANAME"))));
}
