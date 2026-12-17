package airhacks.zdb.rows.boundary;

import static airhacks.zdb.rows.Requirement.Rn.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import airhacks.zdb.query.control.Expression;
import airhacks.zdb.query.control.OpenCursors;
import airhacks.zdb.query.control.QuestionReader;
import airhacks.zdb.rows.Requirement;
import airhacks.zdb.rows.control.Changes;
import airhacks.zdb.rows.control.Outcome;
import airhacks.zdb.rows.control.StoredRows;
import airhacks.zdb.rows.control.ValueReader;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.schema.control.StatementReader.Name;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// The statements of one application session that add, change and remove rows.
/// Each answers with the number of rows it added, changed or removed, and with the notes that Derby gives.
/// `query` reads the conditions, computed values and questions of a statement and holds the cursors of the session.
public class RowStatements {

    Changes changes;
    OpenCursors cursors;

    public RowStatements(Definitions definitions, StoredRows stored) {
        this(definitions, stored, new OpenCursors());
    }

    /// The open cursors of the session are handed in when the session changes or removes the row a cursor is on.
    public RowStatements(Definitions definitions, StoredRows stored, OpenCursors cursors) {
        this.changes = new Changes(definitions, stored);
        this.cursors = cursors;
    }

    @Requirement({ R1_1, R1_2, R1_3, R1_4, R1_5, R1_6, R1_7 })
    public Outcome addRows(UnitOfWork unit, String statement) {
        var reader = QuestionReader.of(statement);
        reader.expect("INSERT", "INTO");
        var name = name(reader);
        var columnNames = seesColumnNames(reader) ? columnNames(reader) : List.<String>of();
        if (!reader.accept("VALUES")) {
            var question = reader.question();
            reader.expectEnd();
            return this.changes.add(unit, name, columnNames, question);
        }
        var rows = rows(reader);
        reader.expectEnd();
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

    @Requirement({ R3_1, R3_2, R3_3, R3_4, R3_5, R3_6, R7_2 })
    public Outcome changeRows(UnitOfWork unit, String statement) {
        var reader = QuestionReader.of(statement);
        reader.expect("UPDATE");
        var name = name(reader);
        var alias = reader.optionalAlias();
        var newValues = newValues(reader);
        var condition = condition(reader);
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

    @Requirement({ R4_1, R4_2, R4_3, R4_4, R4_5, R7_2 })
    public Outcome removeRows(UnitOfWork unit, String statement) {
        var reader = QuestionReader.of(statement);
        reader.expect("DELETE", "FROM");
        var name = name(reader);
        var alias = reader.optionalAlias();
        var condition = condition(reader);
        return this.changes.remove(unit, name, alias == null ? name.name() : alias, condition);
    }

    @Requirement({ R5_1, R5_2, R5_3 })
    public Outcome emptyTable(UnitOfWork unit, String statement) {
        var reader = QuestionReader.of(statement);
        reader.expect("TRUNCATE", "TABLE");
        var name = name(reader);
        reader.expectEnd();
        return this.changes.empty(unit, name);
    }

    @Requirement({ R6_1, R6_3, R6_4 })
    public Outcome changeCurrentRow(UnitOfWork unit, String statement) {
        var reader = QuestionReader.of(statement);
        reader.expect("UPDATE");
        var name = name(reader);
        var newValues = newValues(reader);
        return this.changes.changeCurrent(unit, name, newValues, this.cursors.open(cursorName(reader)));
    }

    @Requirement({ R6_2, R6_3, R6_4 })
    public Outcome removeCurrentRow(UnitOfWork unit, String statement) {
        var reader = QuestionReader.of(statement);
        reader.expect("DELETE", "FROM");
        var name = name(reader);
        return this.changes.removeCurrent(unit, name, this.cursors.open(cursorName(reader)));
    }

    static String cursorName(QuestionReader reader) {
        reader.expect("WHERE", "CURRENT", "OF");
        var cursor = reader.identifier();
        reader.expectEnd();
        return cursor;
    }
}
