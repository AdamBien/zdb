package airhacks.zdb.jdbc.control;

import java.sql.DatabaseMetaData;
import java.sql.Types;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import airhacks.zdb.schema.entity.Column.Kind;
import airhacks.zdb.sessions.control.OpenSession;

/// Answers what exists in a database, in the rows and columns that Derby gives for the same request.
/// Every answer comes from the built-in tables, read through the session of the connection.
public interface Catalog {

    String NO_CATALOG = "";
    String NO_REMARKS = "";
    Set<String> NUMBERS = Set.of("DATA_TYPE", "COLUMN_SIZE", "BUFFER_LENGTH", "DECIMAL_DIGITS", "NUM_PREC_RADIX", "NULLABLE",
            "SQL_DATA_TYPE", "SQL_DATETIME_SUB", "CHAR_OCTET_LENGTH", "ORDINAL_POSITION", "SOURCE_DATA_TYPE", "KEY_SEQ", "TYPE",
            "CARDINALITY", "PAGES");
    Set<String> CHOICES = Set.of("NON_UNIQUE");
    Pattern SIZES = Pattern.compile("\\((\\d+)(?:\\s*,\\s*(\\d+))?\\)");
    Pattern POSITION = Pattern.compile("\\d+");
    String REQUIRED = " NOT NULL";
    int LONG_VARCHAR_LENGTH = 32700;

    String TABLES = """
            SELECT S.SCHEMANAME, T.TABLENAME, T.TABLETYPE FROM SYS.SYSTABLES T
            JOIN SYS.SYSSCHEMAS S ON T.SCHEMAID = S.SCHEMAID""";
    String COLUMNS = """
            SELECT S.SCHEMANAME, T.TABLENAME, C.COLUMNNAME, C.COLUMNNUMBER, C.COLUMNDATATYPE, C.COLUMNDEFAULT, C.AUTOINCREMENTINC
            FROM SYS.SYSCOLUMNS C
            JOIN SYS.SYSTABLES T ON C.REFERENCEID = T.TABLEID
            JOIN SYS.SYSSCHEMAS S ON T.SCHEMAID = S.SCHEMAID""";
    String PRIMARY_KEYS = """
            SELECT S.SCHEMANAME, T.TABLENAME, T.TABLEID, K.CONSTRAINTNAME, G.DESCRIPTOR FROM SYS.SYSCONSTRAINTS K
            JOIN SYS.SYSKEYS Y ON Y.CONSTRAINTID = K.CONSTRAINTID
            JOIN SYS.SYSCONGLOMERATES G ON G.CONGLOMERATEID = Y.CONGLOMERATEID
            JOIN SYS.SYSTABLES T ON K.TABLEID = T.TABLEID
            JOIN SYS.SYSSCHEMAS S ON T.SCHEMAID = S.SCHEMAID
            WHERE K.TYPE = 'P'""";
    String INDEXES = """
            SELECT S.SCHEMANAME, T.TABLENAME, T.TABLEID, G.CONGLOMERATENAME, G.DESCRIPTOR FROM SYS.SYSCONGLOMERATES G
            JOIN SYS.SYSTABLES T ON G.TABLEID = T.TABLEID
            JOIN SYS.SYSSCHEMAS S ON T.SCHEMAID = S.SCHEMAID
            WHERE G.ISINDEX""";
    String COLUMN_NAMES = "SELECT COLUMNNAME FROM SYS.SYSCOLUMNS WHERE REFERENCEID = ? ORDER BY COLUMNNUMBER";
    String SCHEMAS = "SELECT SCHEMANAME FROM SYS.SYSSCHEMAS ORDER BY SCHEMANAME";

    /// The kinds of table that Derby names, by the letter the built-in tables keep for each.
    enum TableType {
        A("SYNONYM"), S("SYSTEM TABLE"), T("TABLE"), V("VIEW");

        String shown;

        TableType(String shown) {
            this.shown = shown;
        }

        static String shown(Object letter) {
            return valueOf(String.valueOf(letter)).shown;
        }
    }

    /// The rows of one answer with the name and the kind of value of each column.
    record Listing(List<String> names, List<Kind> kinds, List<List<Object>> rows) {

        static Listing of(List<String> names, Stream<List<Object>> rows) {
            return new Listing(names, names.stream().map(Catalog::kindOf).toList(), rows.toList());
        }
    }

    /// What Derby states about a type: its number for the platform, its size, its decimal digits and its radix.
    record TypeFacts(int type, String name, Integer size, Integer digits, Integer radix, boolean required) {

        static TypeFacts of(String dataType) {
            var required = dataType.endsWith(REQUIRED);
            var type = required ? dataType.substring(0, dataType.length() - REQUIRED.length()) : dataType;
            var sizes = SIZES.matcher(type);
            var sized = sizes.find();
            var name = sized ? type.substring(0, sizes.start()).strip() : type.strip();
            var first = sized ? Integer.valueOf(sizes.group(1)) : null;
            var second = sized && sizes.group(2) != null ? Integer.valueOf(sizes.group(2)) : null;
            return switch (name) {
                case "SMALLINT" -> new TypeFacts(Types.SMALLINT, name, 5, 0, 10, required);
                case "INTEGER", "INT" -> new TypeFacts(Types.INTEGER, "INTEGER", 10, 0, 10, required);
                case "BIGINT" -> new TypeFacts(Types.BIGINT, name, 19, 0, 10, required);
                case "DECIMAL" -> new TypeFacts(Types.DECIMAL, name, or(first, 5), or(second, 0), 10, required);
                case "NUMERIC" -> new TypeFacts(Types.NUMERIC, name, or(first, 5), or(second, 0), 10, required);
                case "REAL" -> new TypeFacts(Types.REAL, name, 23, null, 2, required);
                case "DOUBLE" -> new TypeFacts(Types.DOUBLE, name, 52, null, 2, required);
                case "CHAR" -> new TypeFacts(Types.CHAR, name, or(first, 1), null, null, required);
                case "VARCHAR" -> new TypeFacts(Types.VARCHAR, name, first, null, null, required);
                case "LONG VARCHAR" -> new TypeFacts(Types.LONGVARCHAR, name, LONG_VARCHAR_LENGTH, null, null, required);
                case "DATE" -> new TypeFacts(Types.DATE, name, 10, 0, 10, required);
                case "TIME" -> new TypeFacts(Types.TIME, name, 8, 0, 10, required);
                case "TIMESTAMP" -> new TypeFacts(Types.TIMESTAMP, name, 29, 9, 10, required);
                case "BOOLEAN" -> new TypeFacts(Types.BOOLEAN, name, 1, null, null, required);
                case "CLOB" -> new TypeFacts(Types.CLOB, name, or(first, Integer.MAX_VALUE), null, null, required);
                case "BLOB" -> new TypeFacts(Types.BLOB, name, or(first, Integer.MAX_VALUE), null, null, required);
                default -> new TypeFacts(Types.OTHER, name, first, second, null, required);
            };
        }

        static Integer or(Integer stated, int otherwise) {
            return stated == null ? Integer.valueOf(otherwise) : stated;
        }

        boolean isText() {
            return this.type == Types.CHAR || this.type == Types.VARCHAR || this.type == Types.LONGVARCHAR;
        }

        /// Derby counts two octets for each character.
        Integer octets() {
            return isText() ? Integer.valueOf(2 * this.size) : null;
        }
    }

    static Kind kindOf(String columnName) {
        if (NUMBERS.contains(columnName)) {
            return Kind.WHOLE_NUMBER;
        }
        return CHOICES.contains(columnName) ? Kind.TRUE_FALSE : Kind.LIMITED_LENGTH_TEXT;
    }

    static List<Object> row(Object... values) {
        return Arrays.asList(values);
    }

    static String text(List<Object> row, int index) {
        return String.valueOf(row.get(index));
    }

    /// A missing pattern matches every name; `%` stands for any text and `_` for one character.
    static boolean matches(String pattern, Object name) {
        if (pattern == null) {
            return true;
        }
        var expression = pattern.chars()
                .mapToObj(character -> switch (character) {
                    case '%' -> ".*";
                    case '_' -> ".";
                    default -> Pattern.quote(String.valueOf((char) character));
                })
                .reduce("", String::concat);
        return String.valueOf(name).matches(expression);
    }

    static boolean names(String asked, Object name) {
        return asked == null || asked.equals(name);
    }

    static Stream<List<Object>> read(OpenSession session, String question, Object... values) {
        return session.run(question, values).rows().stream();
    }

    static Listing tables(OpenSession session, String schemaPattern, String tablePattern, String[] types) {
        var asked = types == null ? null : Set.of(types);
        var names = List.of("TABLE_CAT", "TABLE_SCHEM", "TABLE_NAME", "TABLE_TYPE", "REMARKS", "TYPE_CAT", "TYPE_SCHEM",
                "TYPE_NAME", "SELF_REFERENCING_COL_NAME", "REF_GENERATION");
        var rows = read(session, TABLES)
                .filter(table -> matches(schemaPattern, table.get(0)) && matches(tablePattern, table.get(1)))
                .map(table -> row(NO_CATALOG, table.get(0), table.get(1), TableType.shown(table.get(2)), NO_REMARKS, null,
                        null, null, null, null))
                .filter(table -> asked == null || asked.contains(table.get(3)))
                .sorted(Comparator.comparing((List<Object> table) -> text(table, 3)).thenComparing(table -> text(table, 1))
                        .thenComparing(table -> text(table, 2)));
        return Listing.of(names, rows);
    }

    static Listing columns(OpenSession session, String schemaPattern, String tablePattern, String columnPattern) {
        var names = List.of("TABLE_CAT", "TABLE_SCHEM", "TABLE_NAME", "COLUMN_NAME", "DATA_TYPE", "TYPE_NAME", "COLUMN_SIZE",
                "BUFFER_LENGTH", "DECIMAL_DIGITS", "NUM_PREC_RADIX", "NULLABLE", "REMARKS", "COLUMN_DEF", "SQL_DATA_TYPE",
                "SQL_DATETIME_SUB", "CHAR_OCTET_LENGTH", "ORDINAL_POSITION", "IS_NULLABLE", "SCOPE_CATALOG", "SCOPE_SCHEMA",
                "SCOPE_TABLE", "SOURCE_DATA_TYPE", "IS_AUTOINCREMENT", "IS_GENERATEDCOLUMN");
        var rows = read(session, COLUMNS)
                .filter(column -> matches(schemaPattern, column.get(0)) && matches(tablePattern, column.get(1))
                        && matches(columnPattern, column.get(2)))
                .sorted(Comparator.comparing((List<Object> column) -> text(column, 0)).thenComparing(column -> text(column, 1))
                        .thenComparing(column -> (Integer) column.get(3)))
                .map(Catalog::columnRow);
        return Listing.of(names, rows);
    }

    static List<Object> columnRow(List<Object> column) {
        var facts = TypeFacts.of(text(column, 4));
        var nullable = facts.required() ? DatabaseMetaData.columnNoNulls : DatabaseMetaData.columnNullable;
        return row(NO_CATALOG, column.get(0), column.get(1), column.get(2), facts.type(), facts.name(), facts.size(), null,
                facts.digits(), facts.radix(), nullable, NO_REMARKS, column.get(5), null, null, facts.octets(), column.get(3),
                yesNo(!facts.required()), null, null, null, null, yesNo(column.get(6) != null), yesNo(false));
    }

    static String yesNo(boolean choice) {
        return choice ? "YES" : "NO";
    }

    static Listing primaryKeys(OpenSession session, String schema, String table) {
        var names = List.of("TABLE_CAT", "TABLE_SCHEM", "TABLE_NAME", "COLUMN_NAME", "KEY_SEQ", "PK_NAME");
        var rows = read(session, PRIMARY_KEYS)
                .filter(key -> names(schema, key.get(0)) && names(table, key.get(1)))
                .flatMap(key -> keyRows(session, key))
                .sorted(Comparator.comparing(key -> text(key, 3)));
        return Listing.of(names, rows);
    }

    static Stream<List<Object>> keyRows(OpenSession session, List<Object> key) {
        var columns = indexedColumns(session, key);
        return IntStream.range(0, columns.size())
                .mapToObj(index -> row(NO_CATALOG, key.get(0), key.get(1), columns.get(index), index + 1, key.get(3)));
    }

    /// The names of the columns of an index, in the order of the index. Its descriptor numbers the columns of the table from 1.
    static List<String> indexedColumns(OpenSession session, List<Object> index) {
        var columnNames = read(session, COLUMN_NAMES, index.get(2)).map(column -> text(column, 0)).toList();
        return POSITION.matcher(text(index, 4)).results()
                .map(position -> columnNames.get(Integer.parseInt(position.group()) - 1))
                .toList();
    }

    static Listing indexes(OpenSession session, String schema, String table, boolean uniqueOnly) {
        var names = List.of("TABLE_CAT", "TABLE_SCHEM", "TABLE_NAME", "NON_UNIQUE", "INDEX_QUALIFIER", "INDEX_NAME", "TYPE",
                "ORDINAL_POSITION", "COLUMN_NAME", "ASC_OR_DESC", "CARDINALITY", "PAGES", "FILTER_CONDITION");
        var rows = read(session, INDEXES)
                .filter(index -> names(schema, index.get(0)) && names(table, index.get(1)))
                .filter(index -> !uniqueOnly || isUnique(index))
                .flatMap(index -> indexRows(session, index))
                .sorted(Comparator.comparing((List<Object> index) -> (Boolean) index.get(3))
                        .thenComparing(index -> text(index, 5)).thenComparing(index -> (Integer) index.get(7)));
        return Listing.of(names, rows);
    }

    static boolean isUnique(List<Object> index) {
        return text(index, 4).startsWith("UNIQUE");
    }

    static Stream<List<Object>> indexRows(OpenSession session, List<Object> index) {
        var columns = indexedColumns(session, index);
        return IntStream.range(0, columns.size())
                .mapToObj(position -> row(NO_CATALOG, index.get(0), index.get(1), !isUnique(index), NO_CATALOG, index.get(3),
                        (int) DatabaseMetaData.tableIndexOther, position + 1, columns.get(position), "A", null, null, null));
    }

    static Listing schemas(OpenSession session, String schemaPattern) {
        var rows = read(session, SCHEMAS).filter(schema -> matches(schemaPattern, schema.get(0)))
                .map(schema -> row(schema.get(0), null));
        return Listing.of(List.of("TABLE_SCHEM", "TABLE_CATALOG"), rows);
    }

    static Listing tableTypes() {
        return Listing.of(List.of("TABLE_TYPE"), Stream.of(TableType.values()).map(type -> row(type.shown)));
    }

    static Listing catalogs() {
        return Listing.of(List.of("TABLE_CAT"), Stream.empty());
    }
}
