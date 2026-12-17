import static airhacks.zdb.schema.Requirement.Rn.*;
import airhacks.zdb.rows.boundary.RowStatements;
import airhacks.zdb.rows.control.StoredRows;
import airhacks.zdb.schema.Requirement.Rn;
import airhacks.zdb.schema.boundary.SchemaStatements;
import airhacks.zdb.schema.control.BuiltInTables;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.schema.control.Rejection;
import airhacks.zdb.transactions.entity.UnitOfWork;

static final String OK = "OK";

record Fixture(Definitions definitions, SchemaStatements session, UnitOfWork unit, RowStatements rows) {

    static Fixture create() {
        var definitions = new Definitions();
        return new Fixture(definitions, new SchemaStatements(definitions), new UnitOfWork(), new RowStatements(definitions, new StoredRows()));
    }

    Fixture laterSession() {
        return new Fixture(definitions, new SchemaStatements(definitions), unit, rows);
    }

    void run(String sql) {
        var words = sql.strip().toUpperCase().split("\\s+");
        switch (words.length > 1 ? words[0] + " " + words[1] : words[0]) {
            case "INSERT INTO" -> rows.addRows(unit, sql);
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

static final List<String> TABLE = List.of("CREATE TABLE T (A INT NOT NULL, B INT)");

static List<Case> cases() {
    return List.of(
        new Case(R2_1, TABLE,
            List.of(ok("ALTER TABLE T ADD COLUMN C VARCHAR(10)")),
            List.of(shows("SYSCOLUMNS", List.of(List.of("A", 1), List.of("B", 2), List.of("C", 3)),
                "COLUMNNAME", "COLUMNNUMBER"))),
        new Case(R2_2, TABLE,
            List.of(
                ok("ALTER TABLE T ADD CONSTRAINT T_PK PRIMARY KEY (A)"),
                ok("ALTER TABLE T ADD CONSTRAINT T_CK CHECK (B > 0)")),
            List.of(shows("SYSCONSTRAINTS", List.of(List.of("T_PK", "P"), List.of("T_CK", "C")),
                "CONSTRAINTNAME", "TYPE"))),
        new Case(R2_3, List.of(TABLE.getFirst(), "ALTER TABLE T ADD CONSTRAINT T_PK PRIMARY KEY (A)",
                "ALTER TABLE T ADD CONSTRAINT T_U UNIQUE (B)"),
            List.of(ok("ALTER TABLE T DROP CONSTRAINT T_U"), ok("ALTER TABLE T DROP PRIMARY KEY")),
            List.of(shows("SYSCONSTRAINTS", List.of(), "CONSTRAINTNAME"))),
        new Case(R2_4, TABLE,
            List.of(
                ok("ALTER TABLE T ALTER COLUMN B NOT NULL"),
                ok("ALTER TABLE T ALTER COLUMN B DEFAULT 7"),
                ok("ALTER TABLE T ALTER COLUMN A NULL")),
            List.of(
                shows("SYSCOLUMNS", List.of("INTEGER", "INTEGER NOT NULL"), "COLUMNDATATYPE"),
                shows("SYSCOLUMNS", Arrays.asList(null, "7"), "COLUMNDEFAULT"))),
        new Case(R2_5, List.of(TABLE.getFirst(), "CREATE TABLE P (ID INT NOT NULL PRIMARY KEY)", "INSERT INTO P VALUES (1)",
                "INSERT INTO T VALUES (1, 5), (1, -2), (2, 5)"),
            List.of(
                rejected("ALTER TABLE T ADD CONSTRAINT T_PK PRIMARY KEY (A)", "23505"),
                rejected("ALTER TABLE T ADD CONSTRAINT T_U UNIQUE (A)", "23505"),
                rejected("ALTER TABLE T ADD CONSTRAINT T_FK FOREIGN KEY (A) REFERENCES P (ID)", "X0Y45"),
                rejected("ALTER TABLE T ADD CONSTRAINT T_CK CHECK (B > 0)", "X0Y59"),
                ok("ALTER TABLE T ADD CONSTRAINT T_FITS CHECK (B > -5)"),
                ok("ALTER TABLE T ADD CONSTRAINT T_UNIQUE UNIQUE (A, B)")),
            List.of(shows("SYSCONSTRAINTS", List.of("U", "C", "P"), "TYPE"),
                shows("SYSCOLUMNS", List.of("A", "B", "ID"), "COLUMNNAME"))),
        new Case(R2_6, TABLE,
            List.of(rejected("ALTER TABLE NOPE ADD COLUMN C INT", "42Y55")),
            List.of(shows("SYSTABLES", List.of("T"), "TABLENAME"))),
        new Case(R2_7, List.of(TABLE.getFirst(), "ALTER TABLE T ADD CONSTRAINT T_PK PRIMARY KEY (A)"),
            List.of(
                rejected("ALTER TABLE T DROP CONSTRAINT NOPE", "42X86"),
                rejected("ALTER TABLE T ADD CONSTRAINT T_U PRIMARY KEY (B)", "42X90"),
                rejected("ALTER TABLE T ADD CONSTRAINT T_PK UNIQUE (B)", "X0Y32"),
                rejected("ALTER TABLE T ALTER COLUMN A SET DATA TYPE VARCHAR(5)", "42Z15"),
                rejected("ALTER TABLE T ALTER COLUMN A NULL", "42Z20"),
                rejected("ALTER TABLE T ALTER COLUMN NOPE NOT NULL", "42X14"),
                rejected("ALTER TABLE T ADD COLUMN A INT", "X0Y32")),
            List.of(
                shows("SYSCOLUMNS", List.of("INTEGER NOT NULL", "INTEGER"), "COLUMNDATATYPE"),
                shows("SYSCONSTRAINTS", List.of("T_PK"), "CONSTRAINTNAME"))));
}
