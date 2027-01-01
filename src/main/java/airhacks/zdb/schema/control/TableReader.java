package airhacks.zdb.schema.control;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import airhacks.zdb.schema.control.Rejection.Reason;
import airhacks.zdb.schema.entity.Column;
import airhacks.zdb.schema.entity.Column.Kind;
import airhacks.zdb.schema.entity.Constraint;
import airhacks.zdb.schema.entity.Constraint.RemovalRule;
import airhacks.zdb.schema.entity.Key;
import airhacks.zdb.schema.entity.Table;

/// Reads the columns, keys and constraints of a table definition.
/// A key or constraint without a name carries `null`; a foreign key carries the referenced name as typed.
public class TableReader {

    StatementReader reader;
    String schema;
    List<Column> columns = new ArrayList<>();
    List<Key> keys = new ArrayList<>();
    List<Constraint> constraints = new ArrayList<>();

    TableReader(StatementReader reader, String schema) {
        this.reader = reader;
        this.schema = schema;
    }

    public static Table table(StatementReader reader, String schema, String tableName) {
        var tableReader = new TableReader(reader, schema);
        reader.expect("(");
        do {
            tableReader.element();
        } while (reader.accept(","));
        reader.expect(")");
        return Table.of(tableName, tableReader.columns, tableReader.keys, tableReader.constraints);
    }

    /// One column with the keys and constraints stated beside it, as a table of that single column.
    public static Table column(StatementReader reader, String schema, String tableName) {
        var tableReader = new TableReader(reader, schema);
        tableReader.column();
        return Table.of(tableName, tableReader.columns, tableReader.keys, tableReader.constraints);
    }

    /// One key or constraint, as a table without columns.
    public static Table keyOrConstraint(StatementReader reader, String schema, String tableName) {
        var tableReader = new TableReader(reader, schema);
        if (!tableReader.keyOrConstraint(tableReader.constraintName(), List.of())) {
            throw reader.syntax();
        }
        return Table.of(tableName, List.of(), tableReader.keys, tableReader.constraints);
    }

    void element() {
        var named = constraintName();
        if (keyOrConstraint(named, List.of())) {
            return;
        }
        if (named != null) {
            throw this.reader.syntax();
        }
        column();
    }

    String constraintName() {
        return this.reader.accept("CONSTRAINT") ? this.reader.name().name() : null;
    }

    boolean keyOrConstraint(String name, List<String> ownColumn) {
        if (this.reader.accept("PRIMARY", "KEY")) {
            this.keys.add(Key.of(name, Key.Type.PRIMARY, columnsOr(ownColumn)));
            return true;
        }
        if (this.reader.accept("UNIQUE")) {
            this.keys.add(Key.of(name, Key.Type.UNIQUE, columnsOr(ownColumn)));
            return true;
        }
        if (ownColumn.isEmpty() && this.reader.accept("FOREIGN", "KEY")) {
            var foreignColumns = this.reader.identifierList();
            this.reader.expect("REFERENCES");
            reference(name, foreignColumns);
            return true;
        }
        if (!ownColumn.isEmpty() && this.reader.accept("REFERENCES")) {
            reference(name, ownColumn);
            return true;
        }
        if (this.reader.accept("CHECK")) {
            this.constraints.add(Constraint.check(name, this.reader.parenthesized()));
            return true;
        }
        return false;
    }

    List<String> columnsOr(List<String> ownColumn) {
        return ownColumn.isEmpty() ? this.reader.identifierList() : ownColumn;
    }

    void reference(String name, List<String> foreignColumns) {
        var referenced = this.reader.name();
        var referencedColumns = this.reader.sees("(") ? this.reader.identifierList() : List.<String>of();
        var rule = RemovalRule.NO_ACTION;
        while (this.reader.accept("ON")) {
            if (this.reader.accept("DELETE")) {
                rule = removalRule();
            } else {
                this.reader.expect("UPDATE");
                removalRule();
            }
        }
        this.constraints.add(Constraint.foreignKey(name, foreignColumns, referenced.schemaOr(this.schema),
                referenced.name(), referencedColumns, rule));
    }

    RemovalRule removalRule() {
        if (this.reader.accept("CASCADE")) {
            return RemovalRule.CASCADE;
        }
        if (this.reader.accept("RESTRICT")) {
            return RemovalRule.RESTRICT;
        }
        if (this.reader.accept("SET", "NULL")) {
            return RemovalRule.SET_NULL;
        }
        this.reader.expect("NO", "ACTION");
        return RemovalRule.NO_ACTION;
    }

    void column() {
        var name = this.reader.identifier();
        var type = type(this.reader);
        var column = new Column(name, kindOf(type), type, false, null, false);
        var ownColumn = List.of(name);
        while (!this.reader.atEnd() && !this.reader.sees(",") && !this.reader.sees(")")) {
            column = option(column, ownColumn);
        }
        this.columns.add(column);
    }

    Column option(Column column, List<String> ownColumn) {
        if (this.reader.accept("NOT", "NULL")) {
            return column.mustHaveValue(true);
        }
        if (this.reader.accept("WITH", "DEFAULT") || this.reader.accept("DEFAULT")) {
            return column.withDefault(this.reader.literal());
        }
        if (this.reader.accept("GENERATED")) {
            return automaticNumbering(column);
        }
        if (!keyOrConstraint(constraintName(), ownColumn)) {
            throw this.reader.syntax();
        }
        return column;
    }

    Column automaticNumbering(Column column) {
        var always = this.reader.accept("ALWAYS");
        if (!always) {
            this.reader.expect("BY", "DEFAULT");
        }
        this.reader.expect("AS", "IDENTITY");
        if (this.reader.sees("(")) {
            this.reader.parenthesized();
        }
        var marker = always ? column.defaultValue() : Column.NUMBERED_BY_DEFAULT;
        return new Column(column.name(), column.kind(), column.type(), true, marker, true);
    }

    static Kind kindOf(String type) {
        var typeName = type.contains("(") ? type.substring(0, type.indexOf('(')) : type;
        return Kind.of(typeName).orElseThrow(() -> Reason.NO_SUCH_TYPE.of(typeName));
    }

    public static String type(StatementReader reader) {
        var word = reader.identifier();
        return switch (word) {
            case "INT", "INTEGER" -> "INTEGER";
            case "SMALLINT", "BIGINT", "DATE", "TIME", "TIMESTAMP", "BOOLEAN", "REAL" -> word;
            case "DOUBLE" -> doublePrecision(reader);
            case "FLOAT" -> floatingPoint(reader);
            case "DECIMAL", "DEC", "NUMERIC" -> decimal(reader, word.equals("NUMERIC") ? "NUMERIC" : "DECIMAL");
            case "CHAR", "CHARACTER" -> character(reader);
            case "VARCHAR" -> noBitData(reader, "VARCHAR" + requiredLength(reader));
            case "LONG" -> longVarchar(reader);
            case "CLOB" -> "CLOB" + largeLength(reader);
            case "BLOB" -> "BLOB" + largeLength(reader);
            case "BINARY" -> binaryLargeObject(reader);
            case "XML" -> throw Reason.NOT_IMPLEMENTED.of("XML");
            default -> throw Reason.NO_SUCH_TYPE.of(word);
        };
    }

    static String doublePrecision(StatementReader reader) {
        reader.accept("PRECISION");
        return "DOUBLE";
    }

    static String floatingPoint(StatementReader reader) {
        if (!reader.sees("(")) {
            return "DOUBLE";
        }
        reader.expect("(");
        var precision = reader.number();
        reader.expect(")");
        return precision <= 23 ? "REAL" : "DOUBLE";
    }

    static String decimal(StatementReader reader, String typeName) {
        if (!reader.accept("(")) {
            return typeName + "(5,0)";
        }
        var precision = reader.number();
        var scale = reader.accept(",") ? reader.number() : 0;
        reader.expect(")");
        return String.format(Locale.ROOT, "%s(%d,%d)", typeName, precision, scale);
    }

    static String character(StatementReader reader) {
        if (reader.accept("LARGE", "OBJECT")) {
            return "CLOB" + largeLength(reader);
        }
        var varying = reader.accept("VARYING");
        var length = reader.sees("(") ? requiredLength(reader) : "(1)";
        varying = varying || reader.accept("VARYING");
        return noBitData(reader, (varying ? "VARCHAR" : "CHAR") + length);
    }

    static String longVarchar(StatementReader reader) {
        reader.expect("VARCHAR");
        return noBitData(reader, "LONG VARCHAR");
    }

    static String binaryLargeObject(StatementReader reader) {
        reader.expect("LARGE", "OBJECT");
        return "BLOB" + largeLength(reader);
    }

    static String noBitData(StatementReader reader, String type) {
        if (reader.accept("FOR", "BIT", "DATA")) {
            throw Reason.NOT_IMPLEMENTED.of(type + " FOR BIT DATA");
        }
        return type;
    }

    static String requiredLength(StatementReader reader) {
        reader.expect("(");
        var length = reader.number();
        reader.expect(")");
        if (length < 1) {
            throw Reason.INVALID_LENGTH.of(length);
        }
        return String.format(Locale.ROOT, "(%d)", length);
    }

    static String largeLength(StatementReader reader) {
        if (!reader.accept("(")) {
            return "(2147483647)";
        }
        var length = reader.number();
        var factor = multiplier(reader);
        reader.expect(")");
        return String.format(Locale.ROOT, "(%d)", Math.min(length * factor, Integer.MAX_VALUE));
    }

    static long multiplier(StatementReader reader) {
        if (reader.accept("K")) {
            return 1024L;
        }
        if (reader.accept("M")) {
            return 1024L * 1024;
        }
        return reader.accept("G") ? 1024L * 1024 * 1024 : 1;
    }
}
