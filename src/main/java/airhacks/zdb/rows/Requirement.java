package airhacks.zdb.rows;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/// Generated from the capability spec in [airhacks.zdb.rows] — do not edit.
/// Marks the boundary method or test that realizes the given requirement statements.
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Requirement {

    /// One constant per statement id in the spec's `## Requirements`.
    enum Rn {
        /// When the application adds rows to a table, the BC shall keep every row in the unit of work.
        R1_1("R1.1", "When the application adds rows to a table, the BC shall keep every row in the unit of work."),
        /// When the application leaves out a column with a default value, the BC shall fill the column with that default value.
        R1_2("R1.2", "When the application leaves out a column with a default value, the BC shall fill the column with that default value."),
        /// When the application leaves out a column with automatic numbering, the BC shall fill the column with its next automatic number.
        R1_3("R1.3", "When the application leaves out a column with automatic numbering, the BC shall fill the column with its next automatic number."),
        /// When the application gives "the default" as a value, the BC shall use the default value of the column.
        R1_4("R1.4", "When the application gives \"the default\" as a value, the BC shall use the default value of the column."),
        /// When the application gives a question in place of rows, the BC shall add every row of the answer that `query` gives.
        R1_5("R1.5", "When the application gives a question in place of rows, the BC shall add every row of the answer that `query` gives."),
        /// If the application gives a value for a column with automatic numbering, then the BC shall give the response that Derby gives for that column.
        R1_6("R1.6", "If the application gives a value for a column with automatic numbering, then the BC shall give the response that Derby gives for that column."),
        /// If Derby rejects the same statement to add rows, then the BC shall reject it with the error that Derby gives.
        R1_7("R1.7", "If Derby rejects the same statement to add rows, then the BC shall reject it with the error that Derby gives."),
        /// If a row to add or to change has no value for a column that must have one, then the BC shall reject the statement.
        R2_1("R2.1", "If a row to add or to change has no value for a column that must have one, then the BC shall reject the statement."),
        /// If a row to add or to change violates a primary key or a unique key, then the BC shall reject the statement.
        R2_2("R2.2", "If a row to add or to change violates a primary key or a unique key, then the BC shall reject the statement."),
        /// If a row to add or to change violates an index with the option "no two rows share these values", then the BC shall reject the statement.
        R2_3("R2.3", "If a row to add or to change violates an index with the option \"no two rows share these values\", then the BC shall reject the statement."),
        /// If a row to add or to change violates a foreign key, then the BC shall reject the statement.
        R2_4("R2.4", "If a row to add or to change violates a foreign key, then the BC shall reject the statement."),
        /// If a row to add or to change violates a check, then the BC shall reject the statement.
        R2_5("R2.5", "If a row to add or to change violates a check, then the BC shall reject the statement."),
        /// The BC shall reject a statement that violates the definition with the error that Derby gives for that violation.
        R2_6("R2.6", "The BC shall reject a statement that violates the definition with the error that Derby gives for that violation."),
        /// When a value has another kind than its column and Derby converts it, the BC shall keep the value that Derby keeps.
        R2_7("R2.7", "When a value has another kind than its column and Derby converts it, the BC shall keep the value that Derby keeps."),
        /// If a value does not fit the kind of value of its column, then the BC shall reject the statement with the error that Derby gives.
        R2_8("R2.8", "If a value does not fit the kind of value of its column, then the BC shall reject the statement with the error that Derby gives."),
        /// When the application changes rows with a condition, the BC shall change every row that `query` names for the condition.
        R3_1("R3.1", "When the application changes rows with a condition, the BC shall change every row that `query` names for the condition."),
        /// When the application changes rows without a condition, the BC shall change every row of the table.
        R3_2("R3.2", "When the application changes rows without a condition, the BC shall change every row of the table."),
        /// When a new value is computed, the BC shall keep the value that `query` computes for the row.
        R3_3("R3.3", "When a new value is computed, the BC shall keep the value that `query` computes for the row."),
        /// When the application gives "the default" as a new value, the BC shall use the default value of the column.
        R3_4("R3.4", "When the application gives \"the default\" as a new value, the BC shall use the default value of the column."),
        /// If rows of another table point to a changed key, then the BC shall give the response that Derby gives.
        R3_5("R3.5", "If rows of another table point to a changed key, then the BC shall give the response that Derby gives."),
        /// If Derby rejects the same statement to change rows, then the BC shall reject it with the error that Derby gives.
        R3_6("R3.6", "If Derby rejects the same statement to change rows, then the BC shall reject it with the error that Derby gives."),
        /// When the application removes rows with a condition, the BC shall remove every row that `query` names for the condition.
        R4_1("R4.1", "When the application removes rows with a condition, the BC shall remove every row that `query` names for the condition."),
        /// When the application removes rows without a condition, the BC shall remove every row of the table.
        R4_2("R4.2", "When the application removes rows without a condition, the BC shall remove every row of the table."),
        /// When the BC removes a row that other rows point to, the BC shall do to those rows what their foreign key states.
        R4_3("R4.3", "When the BC removes a row that other rows point to, the BC shall do to those rows what their foreign key states."),
        /// If a foreign key that points to a row to remove forbids the removal, then the BC shall reject the statement with the error that Derby gives.
        R4_4("R4.4", "If a foreign key that points to a row to remove forbids the removal, then the BC shall reject the statement with the error that Derby gives."),
        /// If Derby rejects the same statement to remove rows, then the BC shall reject it with the error that Derby gives.
        R4_5("R4.5", "If Derby rejects the same statement to remove rows, then the BC shall reject it with the error that Derby gives."),
        /// When the application empties a table, the BC shall remove every row of the table.
        R5_1("R5.1", "When the application empties a table, the BC shall remove every row of the table."),
        /// If a foreign key of another table points to the table to empty, then the BC shall give the response that Derby gives.
        R5_2("R5.2", "If a foreign key of another table points to the table to empty, then the BC shall give the response that Derby gives."),
        /// If Derby rejects the same statement to empty a table, then the BC shall reject it with the error that Derby gives.
        R5_3("R5.3", "If Derby rejects the same statement to empty a table, then the BC shall reject it with the error that Derby gives."),
        /// When the application changes the current row of a cursor, the BC shall change the row that the cursor is on.
        R6_1("R6.1", "When the application changes the current row of a cursor, the BC shall change the row that the cursor is on."),
        /// When the application removes the current row of a cursor, the BC shall remove the row that the cursor is on.
        R6_2("R6.2", "When the application removes the current row of a cursor, the BC shall remove the row that the cursor is on."),
        /// If the cursor does not exist, is closed or is on no row, then the BC shall reject the statement with the error that Derby gives.
        R6_3("R6.3", "If the cursor does not exist, is closed or is on no row, then the BC shall reject the statement with the error that Derby gives."),
        /// If Derby rejects the same statement on the current row, then the BC shall reject it with the error that Derby gives.
        R6_4("R6.4", "If Derby rejects the same statement on the current row, then the BC shall reject it with the error that Derby gives."),
        /// When a statement adds, changes or removes rows, the BC shall return the number of those rows.
        R7_1("R7.1", "When a statement adds, changes or removes rows, the BC shall return the number of those rows."),
        /// If no row matches the condition, then the BC shall report success with zero rows and the note that Derby gives.
        R7_2("R7.2", "If no row matches the condition, then the BC shall report success with zero rows and the note that Derby gives."),
        /// If the table of a statement does not exist, then the BC shall reject the statement with the error that Derby gives.
        R7_3("R7.3", "If the table of a statement does not exist, then the BC shall reject the statement with the error that Derby gives."),
        /// If the name in a statement is a view or a built-in table, then the BC shall reject the statement with the error that Derby gives.
        R7_4("R7.4", "If the name in a statement is a view or a built-in table, then the BC shall reject the statement with the error that Derby gives."),
        /// When the application sends the same statement again, the BC shall treat it as a new statement.
        R7_5("R7.5", "When the application sends the same statement again, the BC shall treat it as a new statement."),
        /// When a statement changes rows, the BC shall take the writer role for its unit of work.
        R8_1("R8.1", "When a statement changes rows, the BC shall take the writer role for its unit of work."),
        /// When the unit of work of a statement is undone, the BC shall restore every row and every emptied table to its earlier state.
        R8_2("R8.2", "When the unit of work of a statement is undone, the BC shall restore every row and every emptied table to its earlier state."),
        /// If the application stops before the unit of work of a statement finishes, then the BC shall keep no trace of the statement.
        R8_3("R8.3", "If the application stops before the unit of work of a statement finishes, then the BC shall keep no trace of the statement."),
        /// If a statement fails after it changed rows, then the BC shall keep none of the changes of that statement.
        R8_4("R8.4", "If a statement fails after it changed rows, then the BC shall keep none of the changes of that statement."),
        /// When the application removes a table, the BC shall remove every row of that table.
        R8_5("R8.5", "When the application removes a table, the BC shall remove every row of that table."),
        /// When a session ends, the BC shall remove every row of the temporary tables of that session.
        R9_1("R9.1", "When a session ends, the BC shall remove every row of the temporary tables of that session."),
        /// When a unit of work ends, the BC shall keep or remove the rows of a temporary table as its declaration states.
        R9_2("R9.2", "When a unit of work ends, the BC shall keep or remove the rows of a temporary table as its declaration states.");

        private final String id;
        private final String statement;

        Rn(String id, String statement) {
            this.id = id;
            this.statement = statement;
        }

        public String statement() {
            return this.statement;
        }

        @Override
        public String toString() {
            return this.id;
        }
    }

    Rn[] value();
}
