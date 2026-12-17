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

static final String PARENT = "CREATE TABLE P (ID INT PRIMARY KEY)";

static List<Case> cases() {
    return List.of(
        new Case(R1_1, List.of(),
            List.of(ok("CREATE TABLE T (A INT)")),
            List.of(shows("SYSTABLES", List.of("T"), "TABLENAME"))),
        new Case(R1_2, List.of(),
            List.of(ok("""
                CREATE TABLE K (A SMALLINT, B INT, C BIGINT, D DECIMAL(10,2), E NUMERIC(8), F REAL, G DOUBLE, H FLOAT,
                    I CHAR(3), J VARCHAR(10), K DATE, L TIME, M TIMESTAMP, N BOOLEAN, O CLOB, P BLOB)""")),
            List.of(shows("SYSCOLUMNS", List.of("SMALLINT", "INTEGER", "BIGINT", "DECIMAL(10,2)", "NUMERIC(8,0)", "REAL",
                "DOUBLE", "DOUBLE", "CHAR(3)", "VARCHAR(10)", "DATE", "TIME", "TIMESTAMP", "BOOLEAN",
                "CLOB(2147483647)", "BLOB(2147483647)"), "COLUMNDATATYPE"))),
        new Case(R1_3, List.of(),
            List.of(ok("CREATE TABLE O (A INT NOT NULL, B VARCHAR(5) DEFAULT 'x', C INT GENERATED ALWAYS AS IDENTITY)")),
            List.of(
                shows("SYSCOLUMNS", List.of("INTEGER NOT NULL", "VARCHAR(5)", "INTEGER NOT NULL"), "COLUMNDATATYPE"),
                shows("SYSCOLUMNS", Arrays.asList(null, "'x'", null), "COLUMNDEFAULT"),
                shows("SYSCOLUMNS", Arrays.asList(null, null, 1L), "AUTOINCREMENTINC"))),
        new Case(R1_4, List.of(PARENT),
            List.of(ok("""
                CREATE TABLE C (ID INT NOT NULL, P INT, U INT, CONSTRAINT C_PK PRIMARY KEY (ID),
                    CONSTRAINT C_U UNIQUE (U), CONSTRAINT C_FK FOREIGN KEY (P) REFERENCES P,
                    CONSTRAINT C_CK CHECK (U > 0))""")),
            List.of(
                shows("SYSCONSTRAINTS", List.of("P", "P", "U", "F", "C"), "TYPE"),
                shows("SYSCHECKS", List.of("(U > 0)"), "CHECKDEFINITION"))),
        new Case(R1_5, List.of(PARENT),
            List.of(ok("CREATE TABLE C (P INT REFERENCES P ON DELETE CASCADE)")),
            List.of(shows("SYSFOREIGNKEYS", List.of("C"), "DELETERULE"))),
        new Case(R1_6, List.of("CREATE TABLE T (A INT)", "CREATE VIEW V AS SELECT A FROM T", "CREATE SYNONYM S FOR T"),
            List.of(
                rejected("CREATE TABLE T (B INT)", "X0Y32"),
                rejected("CREATE TABLE V (B INT)", "X0Y32"),
                rejected("CREATE TABLE S (B INT)", "X0Y32")),
            List.of(
                shows("SYSTABLES", List.of("T", "V", "S"), "TABLENAME"),
                shows("SYSCOLUMNS", List.of("A"), "COLUMNNAME"))),
        new Case(R1_7, List.of(),
            List.of(
                rejected("CREATE TABLE X (A XML)", "0A000"),
                rejected("CREATE TABLE X (A CHAR(4) FOR BIT DATA)", "0A000"),
                rejected("CREATE TABLE X (A VARCHAR(4) FOR BIT DATA)", "0A000"),
                rejected("CREATE TABLE X (A PRICE)", "42X94")),
            List.of(shows("SYSTABLES", List.of(), "TABLENAME"))),
        new Case(R1_8, List.of("CREATE TABLE P (ID INT PRIMARY KEY, N INT)", "CREATE TABLE Q (ID INT)"),
            List.of(
                rejected("CREATE TABLE C (P INT REFERENCES NOPE)", "X0Y46"),
                rejected("CREATE TABLE C (P INT REFERENCES P (N))", "X0Y44"),
                rejected("CREATE TABLE C (P INT REFERENCES Q)", "X0Y41")),
            List.of(shows("SYSTABLES", List.of("P", "Q"), "TABLENAME"))),
        new Case(R1_9, List.of(),
            List.of(
                rejected("CREATE TABLE D (A INT, A INT)", "42X12"),
                rejected("CREATE TABLE D (A INT PRIMARY KEY, B INT NOT NULL, PRIMARY KEY (B))", "42X90"),
                rejected("CREATE TABLE D (A INT, UNIQUE (B))", "42X93"),
                rejected("CREATE TABLE D (A INT, CONSTRAINT N UNIQUE (A), CONSTRAINT N CHECK (A > 0))", "42X91"),
                rejected("CREATE TABLE SYS.D (A INT)", "42X62"),
                rejected("CREATE TABLE D (A INT,)", "42X01")),
            List.of(shows("SYSTABLES", List.of(), "TABLENAME"))));
}
