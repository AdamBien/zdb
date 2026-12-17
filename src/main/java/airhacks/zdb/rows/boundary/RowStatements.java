package airhacks.zdb.rows.boundary;

import static airhacks.zdb.rows.Requirement.Rn.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import airhacks.zdb.rows.Requirement;
import airhacks.zdb.rows.control.Changes;
import airhacks.zdb.rows.control.StoredRows;
import airhacks.zdb.rows.control.ValueReader;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.schema.control.Rejection.Reason;
import airhacks.zdb.schema.control.StatementReader;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// The statements that add, change and remove rows. Each answers with the number of rows it added, changed or removed.
/// Conditions, computed values, questions and cursors belong to `query`; until it exists a statement with one is rejected.
public class RowStatements {

    static final String CONDITIONS = "a condition (WHERE)";
    static final String QUESTIONS = "rows from a question";
    static final String CURSORS = "the current row of a cursor";

    Changes changes;

    public RowStatements(Definitions definitions, StoredRows stored) {
        this.changes = new Changes(definitions, stored);
    }

    @Requirement({ R1_1, R1_2, R1_3, R1_4, R1_5, R1_6, R1_7 })
    public long addRows(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("INSERT", "INTO");
        var name = reader.name();
        var columnNames = reader.sees("(") ? reader.identifierList() : List.<String>of();
        if (!reader.accept("VALUES")) {
            throw Reason.NOT_IMPLEMENTED.of(QUESTIONS);
        }
        var rows = rows(reader);
        reader.expectEnd();
        return this.changes.add(unit, name, columnNames, rows);
    }

    static List<List<Object>> rows(StatementReader reader) {
        var rows = new ArrayList<List<Object>>();
        do {
            rows.add(row(reader));
        } while (reader.accept(","));
        return rows;
    }

    static List<Object> row(StatementReader reader) {
        if (!reader.accept("(")) {
            return Collections.singletonList(ValueReader.value(reader));
        }
        var values = new ArrayList<>();
        do {
            values.add(ValueReader.value(reader));
        } while (reader.accept(","));
        reader.expect(")");
        return values;
    }

    @Requirement({ R3_1, R3_2, R3_3, R3_4, R3_5, R3_6 })
    public long changeRows(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("UPDATE");
        var name = reader.name();
        var newValues = newValues(reader);
        requireNoCondition(reader);
        return this.changes.change(unit, name, newValues);
    }

    static Map<String, Object> newValues(StatementReader reader) {
        reader.expect("SET");
        var newValues = new LinkedHashMap<String, Object>();
        do {
            var column = reader.identifier();
            reader.expect("=");
            newValues.put(column, ValueReader.value(reader));
        } while (reader.accept(","));
        return newValues;
    }

    @Requirement({ R4_1, R4_2, R4_3, R4_4, R4_5 })
    public long removeRows(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("DELETE", "FROM");
        var name = reader.name();
        requireNoCondition(reader);
        return this.changes.remove(unit, name);
    }

    static void requireNoCondition(StatementReader reader) {
        if (reader.sees("WHERE", "CURRENT", "OF")) {
            throw Reason.NOT_IMPLEMENTED.of(CURSORS);
        }
        if (reader.sees("WHERE")) {
            throw Reason.NOT_IMPLEMENTED.of(CONDITIONS);
        }
        reader.expectEnd();
    }

    @Requirement({ R5_1, R5_2, R5_3 })
    public long emptyTable(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("TRUNCATE", "TABLE");
        var name = reader.name();
        reader.expectEnd();
        return this.changes.empty(unit, name);
    }

    @Requirement({ R6_1, R6_3, R6_4 })
    public long changeCurrentRow(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("UPDATE");
        reader.name();
        newValues(reader);
        reader.expect("WHERE", "CURRENT", "OF");
        throw Reason.NOT_IMPLEMENTED.of(CURSORS);
    }

    @Requirement({ R6_2, R6_3, R6_4 })
    public long removeCurrentRow(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("DELETE", "FROM");
        reader.name();
        reader.expect("WHERE", "CURRENT", "OF");
        throw Reason.NOT_IMPLEMENTED.of(CURSORS);
    }
}
