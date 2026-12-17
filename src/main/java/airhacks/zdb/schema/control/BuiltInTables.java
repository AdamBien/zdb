package airhacks.zdb.schema.control;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import airhacks.zdb.schema.control.Rejection.Reason;
import airhacks.zdb.schema.entity.Column;
import airhacks.zdb.schema.entity.Column.Kind;
import airhacks.zdb.schema.entity.Constraint;
import airhacks.zdb.schema.entity.Key;
import airhacks.zdb.schema.entity.Schema;
import airhacks.zdb.schema.entity.Sequence;
import airhacks.zdb.schema.entity.Synonym;
import airhacks.zdb.schema.entity.Table;
import airhacks.zdb.schema.entity.View;

/// Derby's built-in tables, derived from the definitions on every read.
public interface BuiltInTables {

    enum BuiltIn {
        SYSSCHEMAS("SCHEMAID", "SCHEMANAME", "AUTHORIZATIONID"),
        SYSTABLES("TABLEID", "TABLENAME", "TABLETYPE", "SCHEMAID", "LOCKGRANULARITY"),
        SYSCOLUMNS("REFERENCEID", "COLUMNNAME", "COLUMNNUMBER", "COLUMNDATATYPE", "COLUMNDEFAULT", "COLUMNDEFAULTID",
                "AUTOINCREMENTVALUE", "AUTOINCREMENTSTART", "AUTOINCREMENTINC", "AUTOINCREMENTCYCLE"),
        SYSCONGLOMERATES("SCHEMAID", "TABLEID", "CONGLOMERATENUMBER", "CONGLOMERATENAME", "ISINDEX", "DESCRIPTOR",
                "ISCONSTRAINT", "CONGLOMERATEID"),
        SYSCONSTRAINTS("CONSTRAINTID", "TABLEID", "CONSTRAINTNAME", "TYPE", "SCHEMAID", "STATE", "REFERENCECOUNT"),
        SYSKEYS("CONSTRAINTID", "CONGLOMERATEID"),
        SYSFOREIGNKEYS("CONSTRAINTID", "CONGLOMERATEID", "KEYCONSTRAINTID", "DELETERULE", "UPDATERULE"),
        SYSCHECKS("CONSTRAINTID", "CHECKDEFINITION", "REFERENCEDCOLUMNS"),
        SYSVIEWS("TABLEID", "VIEWDEFINITION", "CHECKOPTION", "COMPILATIONSCHEMAID"),
        SYSSEQUENCES("SEQUENCEID", "SEQUENCENAME", "SCHEMAID", "SEQUENCEDATATYPE", "CURRENTVALUE", "STARTVALUE",
                "MINIMUMVALUE", "MAXIMUMVALUE", "INCREMENT", "CYCLEOPTION"),
        SYSALIASES("ALIASID", "ALIAS", "SCHEMAID", "JAVACLASSNAME", "ALIASTYPE", "NAMESPACE", "SYSTEMALIAS",
                "ALIASINFO", "SPECIFICNAME"),
        SYSDEPENDS("DEPENDENTID", "DEPENDENTFINDER", "PROVIDERID", "PROVIDERFINDER"),
        SYSSTATISTICS("STATID", "REFERENCEID", "TABLEID", "CREATIONTIMESTAMP", "TYPE", "VALID", "COLCOUNT",
                "STATISTICS");

        List<String> columns;

        BuiltIn(String... columns) {
            this.columns = List.of(columns);
        }

        Table definition() {
            return Table.of(name(), this.columns.stream().map(BuiltInTables::column).toList(), List.of(), List.of());
        }
    }

    static Column column(String name) {
        return new Column(name, Kind.LIMITED_LENGTH_TEXT, "VARCHAR(128)", false, null, false);
    }

    static List<Table> definitions() {
        return Stream.of(BuiltIn.values()).map(BuiltIn::definition).toList();
    }

    static List<String> names() {
        return Stream.of(BuiltIn.values()).map(BuiltIn::name).toList();
    }

    static BuiltIn builtIn(String tableName) {
        return Stream.of(BuiltIn.values()).filter(builtIn -> builtIn.name().equals(tableName)).findFirst()
                .orElseThrow(() -> Reason.NO_SUCH_RELATION.of(Definitions.BUILT_IN_SCHEMA + "." + tableName));
    }

    static List<String> columns(String tableName) {
        return builtIn(tableName).columns;
    }

    static List<List<Object>> rows(Definitions definitions, String tableName) {
        var schemas = definitions.schemas();
        return switch (builtIn(tableName)) {
            case SYSSCHEMAS -> schemas.stream().map(BuiltInTables::schemaRow).toList();
            case SYSTABLES -> perSchema(schemas, BuiltInTables::tableRows);
            case SYSCOLUMNS -> perTable(schemas, BuiltInTables::columnRows);
            case SYSCONGLOMERATES -> numbered(perSchema(schemas, BuiltInTables::conglomerateRows));
            case SYSCONSTRAINTS -> perSchema(schemas, schema -> constraintRows(definitions, schema));
            case SYSKEYS -> perTable(schemas, BuiltInTables::keyRows);
            case SYSFOREIGNKEYS -> perTable(schemas, table -> foreignKeyRows(definitions, table));
            case SYSCHECKS -> perTable(schemas, BuiltInTables::checkRows);
            case SYSVIEWS -> perSchema(schemas, BuiltInTables::viewRows);
            case SYSSEQUENCES -> perSchema(schemas, BuiltInTables::sequenceRows);
            case SYSALIASES -> perSchema(schemas, BuiltInTables::synonymRows);
            case SYSDEPENDS -> perSchema(schemas, schema -> dependencyRows(definitions, schema));
            case SYSSTATISTICS -> List.of();
        };
    }

    static List<List<Object>> perSchema(java.util.Collection<Schema> schemas, Function<Schema, Stream<List<Object>>> rows) {
        return schemas.stream().flatMap(rows).toList();
    }

    static List<List<Object>> perTable(java.util.Collection<Schema> schemas, Function<Table, Stream<List<Object>>> rows) {
        return schemas.stream().flatMap(schema -> schema.tables().values().stream()).flatMap(rows).toList();
    }

    static List<Object> row(Object... values) {
        return Arrays.asList(values);
    }

    static List<Object> schemaRow(Schema schema) {
        var owner = Definitions.BUILT_IN_SCHEMA.equals(schema.name()) ? "DBA" : Definitions.DEFAULT_SCHEMA;
        return row(schema.id(), schema.name(), owner);
    }

    static Stream<List<Object>> tableRows(Schema schema) {
        var tableType = Definitions.BUILT_IN_SCHEMA.equals(schema.name()) ? "S" : "T";
        return Stream.of(
                schema.tables().values().stream().map(table -> row(table.id(), table.name(), tableType, schema.id(), "R")),
                schema.views().values().stream().map(view -> row(view.id(), view.name(), "V", schema.id(), "R")),
                schema.synonyms().values().stream().map(synonym -> row(synonym.id(), synonym.name(), "A", schema.id(), "R")))
                .flatMap(Function.identity());
    }

    static Stream<List<Object>> columnRows(Table table) {
        return IntStream.range(0, table.columns().size())
                .mapToObj(index -> columnRow(table, index));
    }

    static List<Object> columnRow(Table table, int index) {
        var column = table.columns().get(index);
        var step = column.automaticNumbering() ? Long.valueOf(1) : null;
        return row(table.id(), column.name(), index + 1, column.dataType(), column.defaultValue(), null, step, step,
                step, false);
    }

    /// One row for the rows of each table, one for each index, and one for the index behind each key and foreign key.
    static Stream<List<Object>> conglomerateRows(Schema schema) {
        return schema.tables().values().stream().flatMap(table -> Stream.of(
                Stream.of(row(schema.id(), table.id(), null, table.id(), false, null, false, table.id())),
                table.indexes().stream().map(index -> row(schema.id(), table.id(), null, index.name(), true,
                        descriptor(table, index.columns(), index.noSharedValues()), false, index.id())),
                table.keys().stream().map(key -> row(schema.id(), table.id(), null, key.name(), true,
                        descriptor(table, key.columns(), true), true, key.id())),
                table.constraints().stream().filter(Constraint::isForeignKey)
                        .map(constraint -> row(schema.id(), table.id(), null, constraint.name(), true,
                                descriptor(table, constraint.columns(), false), true, constraint.id())))
                .flatMap(Function.identity()));
    }

    static String descriptor(Table table, List<String> columnNames, boolean noSharedValues) {
        var positions = columnNames.stream()
                .map(name -> String.valueOf(table.position(name)))
                .collect(Collectors.joining(", "));
        return "%sBTREE (%s)".formatted(noSharedValues ? "UNIQUE " : "", positions);
    }

    static List<List<Object>> numbered(List<List<Object>> rows) {
        IntStream.range(0, rows.size()).forEach(index -> rows.get(index).set(2, (long) index + 1));
        return rows;
    }

    static Stream<List<Object>> constraintRows(Definitions definitions, Schema schema) {
        return schema.tables().values().stream().flatMap(table -> Stream.concat(
                table.keys().stream().map(key -> row(key.id(), table.id(), key.name(), String.valueOf(key.type().code()),
                        schema.id(), "E", (int) table.referenceCount(key, definitions.allTables(), schema.name()))),
                table.constraints().stream().map(constraint -> row(constraint.id(), table.id(), constraint.name(),
                        String.valueOf(constraint.type().code()), schema.id(), "E", 0))));
    }

    static Stream<List<Object>> keyRows(Table table) {
        return table.keys().stream().map(key -> row(key.id(), key.id()));
    }

    static Stream<List<Object>> foreignKeyRows(Definitions definitions, Table table) {
        return table.constraints().stream().filter(Constraint::isForeignKey)
                .map(constraint -> row(constraint.id(), constraint.id(), referencedKeyId(definitions, constraint),
                        String.valueOf(constraint.removalRule().code()), "R"));
    }

    static String referencedKeyId(Definitions definitions, Constraint constraint) {
        return definitions.schema(constraint.referencedSchema()).tables().get(constraint.referencedTable())
                .keyOver(constraint.referencedColumns()).map(Key::id).orElse(null);
    }

    static Stream<List<Object>> checkRows(Table table) {
        return table.constraints().stream().filter(constraint -> !constraint.isForeignKey())
                .map(constraint -> row(constraint.id(), constraint.check(), ""));
    }

    static Stream<List<Object>> viewRows(Schema schema) {
        return schema.views().values().stream().map(view -> row(view.id(), view.definition(), "N", schema.id()));
    }

    static Stream<List<Object>> sequenceRows(Schema schema) {
        return schema.sequences().values().stream().map(sequence -> sequenceRow(schema, sequence));
    }

    static List<Object> sequenceRow(Schema schema, Sequence sequence) {
        return row(sequence.id(), sequence.name(), schema.id(), sequence.dataType(), sequence.start(), sequence.start(),
                (long) Integer.MIN_VALUE, (long) Integer.MAX_VALUE, sequence.increment(), sequence.cycles() ? "Y" : "N");
    }

    static Stream<List<Object>> synonymRows(Schema schema) {
        return schema.synonyms().values().stream().map(synonym -> synonymRow(schema, synonym));
    }

    static List<Object> synonymRow(Schema schema, Synonym synonym) {
        return row(synonym.id(), synonym.name(), schema.id(), null, "S", "S", false, synonym.target(), synonym.name());
    }

    static Stream<List<Object>> dependencyRows(Definitions definitions, Schema schema) {
        return schema.views().values().stream().flatMap(view -> view.reliesOn().stream()
                .map(qualifiedName -> row(view.id(), "View", relationId(definitions, qualifiedName), "Table")));
    }

    static String relationId(Definitions definitions, String qualifiedName) {
        var separator = qualifiedName.indexOf('.');
        var schema = definitions.schema(qualifiedName.substring(0, separator));
        var relationName = qualifiedName.substring(separator + 1);
        return Stream.<Function<Schema, String>>of(
                owner -> idOf(owner.tables().get(relationName)),
                owner -> idOf(owner.views().get(relationName)),
                owner -> idOf(owner.synonyms().get(relationName)))
                .map(lookup -> lookup.apply(schema)).filter(java.util.Objects::nonNull).findFirst().orElse(null);
    }

    static String idOf(Object definition) {
        return switch (definition) {
            case Table table -> table.id();
            case View view -> view.id();
            case Synonym synonym -> synonym.id();
            case null, default -> null;
        };
    }
}
