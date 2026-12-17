package airhacks.zdb.rows.control;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import airhacks.zdb.query.control.Answering;
import airhacks.zdb.query.control.Expression;
import airhacks.zdb.query.control.OpenCursors;
import airhacks.zdb.query.control.QuestionReader;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.schema.control.StatementReader.Name;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// What the statements of one application session state about rows: each is read and handed to the changes.
public class StatedChanges {

    Changes changes;
    OpenCursors cursors;

    public StatedChanges(Definitions definitions, StoredRows stored) {
        this(definitions, stored, new OpenCursors());
    }

    /// The open cursors of the session are handed in when the session changes or removes the row a cursor is on.
    public StatedChanges(Definitions definitions, StoredRows stored, OpenCursors cursors) {
        this.changes = new Changes(definitions, stored);
        this.cursors = cursors;
    }

    /// From now on an unqualified name in a statement refers to this schema.
    public void inSchema(String currentSchema) {
        this.changes.inSchema(currentSchema);
    }

    public Outcome addRows(UnitOfWork unit, String statement, Object... values) {
        var reader = QuestionReader.of(statement);
        this.changes.given(values);
        reader.expect("INSERT", "INTO");
        var name = name(reader);
        var columnNames = seesColumnNames(reader) ? columnNames(reader) : List.<String>of();
        if (!reader.accept("VALUES")) {
            var question = reader.question();
            reader.expectEnd();
            Answering.requireValues(reader.parameters(), values.length);
            return this.changes.add(unit, name, columnNames, question);
        }
        var rows = rows(reader);
        reader.expectEnd();
        Answering.requireValues(reader.parameters(), values.length);
        return this.changes.add(unit, name, columnNames, rows);
    }

    static Name name(QuestionReader reader) {
        var first = reader.identifier();
        return reader.accept(".") ? new Name(first, reader.identifier()) : new Name(null, first);
    }

    static boolean seesColumnNames(QuestionReader reader) {
        return reader.sees("(") && !reader.sees("(", "SELECT") && !reader.sees("(", "VALUES");
    }

    static List<String> columnNames(QuestionReader reader) {
        reader.expect("(");
        return reader.columnNames();
    }

    static List<List<Object>> rows(QuestionReader reader) {
        var rows = new ArrayList<List<Object>>();
        do {
            rows.add(row(reader));
        } while (reader.accept(","));
        return rows;
    }

    static List<Object> row(QuestionReader reader) {
        if (!reader.accept("(")) {
            return List.of(value(reader));
        }
        var values = new ArrayList<>();
        do {
            values.add(value(reader));
        } while (reader.accept(","));
        reader.expect(")");
        return values;
    }

    /// A computed value, or the marker for "the default".
    static Object value(QuestionReader reader) {
        return reader.accept("DEFAULT") ? ValueReader.DEFAULT : reader.expression();
    }

    public Outcome changeRows(UnitOfWork unit, String statement, Object... values) {
        var reader = QuestionReader.of(statement);
        this.changes.given(values);
        reader.expect("UPDATE");
        var name = name(reader);
        var alias = reader.optionalAlias();
        var newValues = newValues(reader);
        var condition = condition(reader);
        Answering.requireValues(reader.parameters(), values.length);
        return this.changes.change(unit, name, alias == null ? name.name() : alias, newValues, condition);
    }

    static Map<String, Object> newValues(QuestionReader reader) {
        reader.expect("SET");
        var newValues = new LinkedHashMap<String, Object>();
        do {
            var column = reader.identifier();
            reader.expect("=");
            newValues.put(column, value(reader));
        } while (reader.accept(","));
        return newValues;
    }

    /// The condition that ends the statement; null when the statement has none.
    static Expression condition(QuestionReader reader) {
        var condition = reader.accept("WHERE") ? reader.expression() : null;
        reader.expectEnd();
        return condition;
    }

    public Outcome removeRows(UnitOfWork unit, String statement, Object... values) {
        var reader = QuestionReader.of(statement);
        this.changes.given(values);
        reader.expect("DELETE", "FROM");
        var name = name(reader);
        var alias = reader.optionalAlias();
        var condition = condition(reader);
        Answering.requireValues(reader.parameters(), values.length);
        return this.changes.remove(unit, name, alias == null ? name.name() : alias, condition);
    }

    public Outcome emptyTable(UnitOfWork unit, String statement, Object... values) {
        var reader = QuestionReader.of(statement);
        this.changes.given(values);
        reader.expect("TRUNCATE", "TABLE");
        var name = name(reader);
        reader.expectEnd();
        Answering.requireValues(reader.parameters(), values.length);
        return this.changes.empty(unit, name);
    }

    public Outcome changeCurrentRow(UnitOfWork unit, String statement, Object... values) {
        var reader = QuestionReader.of(statement);
        this.changes.given(values);
        reader.expect("UPDATE");
        var name = name(reader);
        var newValues = newValues(reader);
        Answering.requireValues(reader.parameters(), values.length);
        return this.changes.changeCurrent(unit, name, newValues, this.cursors.open(cursorName(reader)));
    }

    public Outcome removeCurrentRow(UnitOfWork unit, String statement, Object... values) {
        var reader = QuestionReader.of(statement);
        this.changes.given(values);
        reader.expect("DELETE", "FROM");
        var name = name(reader);
        Answering.requireValues(reader.parameters(), values.length);
        return this.changes.removeCurrent(unit, name, this.cursors.open(cursorName(reader)));
    }

    static String cursorName(QuestionReader reader) {
        reader.expect("WHERE", "CURRENT", "OF");
        var cursor = reader.identifier();
        reader.expectEnd();
        return cursor;
    }
}
