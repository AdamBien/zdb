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

static final Map<String, List<String>> DERBY = derby();

static Map<String, List<String>> derby() {
    var tables = new LinkedHashMap<String, List<String>>();
    tables.put("SYSSCHEMAS", List.of("SCHEMAID", "SCHEMANAME", "AUTHORIZATIONID"));
    tables.put("SYSTABLES", List.of("TABLEID", "TABLENAME", "TABLETYPE", "SCHEMAID", "LOCKGRANULARITY"));
    tables.put("SYSCOLUMNS", List.of("REFERENCEID", "COLUMNNAME", "COLUMNNUMBER", "COLUMNDATATYPE", "COLUMNDEFAULT",
            "COLUMNDEFAULTID", "AUTOINCREMENTVALUE", "AUTOINCREMENTSTART", "AUTOINCREMENTINC", "AUTOINCREMENTCYCLE"));
    tables.put("SYSCONGLOMERATES", List.of("SCHEMAID", "TABLEID", "CONGLOMERATENUMBER", "CONGLOMERATENAME", "ISINDEX",
            "DESCRIPTOR", "ISCONSTRAINT", "CONGLOMERATEID"));
    tables.put("SYSCONSTRAINTS", List.of("CONSTRAINTID", "TABLEID", "CONSTRAINTNAME", "TYPE", "SCHEMAID", "STATE",
            "REFERENCECOUNT"));
    tables.put("SYSKEYS", List.of("CONSTRAINTID", "CONGLOMERATEID"));
    tables.put("SYSFOREIGNKEYS", List.of("CONSTRAINTID", "CONGLOMERATEID", "KEYCONSTRAINTID", "DELETERULE", "UPDATERULE"));
    tables.put("SYSCHECKS", List.of("CONSTRAINTID", "CHECKDEFINITION", "REFERENCEDCOLUMNS"));
    tables.put("SYSVIEWS", List.of("TABLEID", "VIEWDEFINITION", "CHECKOPTION", "COMPILATIONSCHEMAID"));
    tables.put("SYSSEQUENCES", List.of("SEQUENCEID", "SEQUENCENAME", "SCHEMAID", "SEQUENCEDATATYPE", "CURRENTVALUE",
            "STARTVALUE", "MINIMUMVALUE", "MAXIMUMVALUE", "INCREMENT", "CYCLEOPTION"));
    tables.put("SYSALIASES", List.of("ALIASID", "ALIAS", "SCHEMAID", "JAVACLASSNAME", "ALIASTYPE", "NAMESPACE",
            "SYSTEMALIAS", "ALIASINFO", "SPECIFICNAME"));
    tables.put("SYSDEPENDS", List.of("DEPENDENTID", "DEPENDENTFINDER", "PROVIDERID", "PROVIDERFINDER"));
    tables.put("SYSSTATISTICS", List.of("STATID", "REFERENCEID", "TABLEID", "CREATIONTIMESTAMP", "TYPE", "VALID",
            "COLCOUNT", "STATISTICS"));
    return tables;
}
static final List<String> NOT_OFFERED = List.of("SYSTRIGGERS", "SYSSTATEMENTS", "SYSFILES",
        "SYSROLES", "SYSTABLEPERMS", "SYSCOLPERMS", "SYSROUTINEPERMS", "SYSPERMS", "SYSUSERS", "SYSDUMMY1");

static Object columnsPerTable(Fixture fixture) {
    var offered = new LinkedHashMap<String, List<String>>();
    BuiltInTables.names().forEach(name -> offered.put(name, BuiltInTables.columns(name)));
    return offered;
}

static Object builtInRows(Fixture fixture) {
    return BuiltInTables.rows(fixture.definitions(), "SYSTABLES").stream()
            .filter(row -> "S".equals(row.get(2)))
            .map(row -> row.get(1))
            .toList();
}

static Object indexes(Fixture fixture) {
    return fixture.values("SYSCONGLOMERATES", "CONGLOMERATENAME", "ISINDEX", "DESCRIPTOR", "ISCONSTRAINT").stream()
            .map(row -> (List<?>) row)
            .filter(row -> Boolean.TRUE.equals(row.get(1)))
            .map(row -> List.of(row.get(0), row.get(2), row.get(3)))
            .toList();
}

static String refusal(String table) {
    try {
        BuiltInTables.columns(table);
        return OK;
    } catch (Rejection rejection) {
        return rejection.sqlState();
    }
}

static Object refusals(Fixture fixture) {
    return NOT_OFFERED.stream().map(table -> refusal(table)).distinct().toList();
}

static List<Case> cases() {
    return List.of(
        new Case(R10_1, List.of(), List.of(),
            List.of(check("offered built-in tables", fixture -> BuiltInTables.names(), List.copyOf(DERBY.keySet())))),
        new Case(R10_2, List.of(), List.of(),
            List.of(check("columns of the built-in tables", fixture -> columnsPerTable(fixture), DERBY))),
        new Case(R10_3, List.of(),
            List.of(ok("CREATE TABLE T (A INT NOT NULL PRIMARY KEY, B VARCHAR(10))"), ok("CREATE INDEX I ON T (B, A)")),
            List.of(
                shows("SYSTABLES", List.of(List.of("T", "T", "R")), "TABLENAME", "TABLETYPE", "LOCKGRANULARITY"),
                shows("SYSCOLUMNS", List.of(List.of("A", 1, "INTEGER NOT NULL"), List.of("B", 2, "VARCHAR(10)")),
                    "COLUMNNAME", "COLUMNNUMBER", "COLUMNDATATYPE"),
                shows("SYSCONSTRAINTS", List.of(List.of("P", "E", 0)), "TYPE", "STATE", "REFERENCECOUNT"),
                check("number of key rows", fixture -> fixture.values("SYSKEYS", "CONSTRAINTID").size(), 1),
                check("indexes", fixture -> indexes(fixture), List.of(
                    List.of("I", "BTREE (2, 1)", false),
                    List.of("SQL000000000000000001", "UNIQUE BTREE (1)", true))))),
        new Case(R10_4, List.of("CREATE TABLE T (A INT NOT NULL PRIMARY KEY, B VARCHAR(10))"),
            List.of(ok("DROP TABLE T")),
            List.of(
                shows("SYSTABLES", List.of(), "TABLENAME"),
                shows("SYSCOLUMNS", List.of(), "COLUMNNAME"),
                shows("SYSCONSTRAINTS", List.of(), "TYPE"),
                shows("SYSKEYS", List.of(), "CONSTRAINTID"),
                check("indexes", fixture -> indexes(fixture), List.of()))),
        new Case(R10_5, List.of(), List.of(),
            List.of(
                check("built-in tables in SYSTABLES", fixture -> builtInRows(fixture), List.copyOf(DERBY.keySet())),
                shows("SYSTABLES", List.of(), "TABLENAME"))),
        new Case(R10_6, List.of(), List.of(),
            List.of(check("refusal of other Derby built-in tables", fixture -> refusals(fixture), List.of("42X05")))));
}
