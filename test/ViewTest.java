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

static final String TABLE = "CREATE TABLE T (A INT)";
static final String VIEW = "CREATE VIEW V AS SELECT A FROM T";

static List<Case> cases() {
    return List.of(
        new Case(R6_1, List.of(TABLE),
            List.of(ok(VIEW), ok("CREATE VIEW W (X) AS SELECT v.A FROM V AS v, SYS.SYSTABLES s WHERE v.A > 0")),
            List.of(
                shows("SYSTABLES", List.of(List.of("T", "T"), List.of("V", "V"), List.of("W", "V")), "TABLENAME", "TABLETYPE"),
                check("definition of V", fixture -> fixture.values("SYSVIEWS", "VIEWDEFINITION").getFirst(), VIEW),
                check("providers of the views", fixture -> fixture.values("SYSDEPENDS", "PROVIDERFINDER").size(), 3))),
        new Case(R6_2, List.of(TABLE),
            List.of(
                rejected("CREATE VIEW V AS SELECT A FROM NOPE", "42X05"),
                rejected("CREATE VIEW V AS SELECT A FROM T JOIN NOPE ON 1 = 1", "42X05")),
            List.of(shows("SYSVIEWS", List.of(), "VIEWDEFINITION"))),
        new Case(R6_3, List.of(TABLE, VIEW, "CREATE SYNONYM S FOR T"),
            List.of(
                rejected("CREATE VIEW T AS SELECT A FROM T", "X0Y32"),
                rejected("CREATE VIEW V AS SELECT A FROM T", "X0Y32"),
                rejected("CREATE VIEW S AS SELECT A FROM T", "X0Y32")),
            List.of(shows("SYSTABLES", List.of("T", "V", "S"), "TABLENAME"))),
        new Case(R6_4, List.of(TABLE, VIEW),
            List.of(ok("DROP VIEW V"), ok("DROP TABLE T")),
            List.of(
                shows("SYSVIEWS", List.of(), "VIEWDEFINITION"),
                shows("SYSDEPENDS", List.of(), "DEPENDENTID"))),
        new Case(R6_5, List.of(TABLE, VIEW, "CREATE VIEW W AS SELECT A FROM V"),
            List.of(rejected("DROP VIEW NOPE", "X0X05"), rejected("DROP VIEW T", "X0X05"), rejected("DROP VIEW V", "X0Y23")),
            List.of(shows("SYSVIEWS", List.of(VIEW, "CREATE VIEW W AS SELECT A FROM V"), "VIEWDEFINITION"))));
}
