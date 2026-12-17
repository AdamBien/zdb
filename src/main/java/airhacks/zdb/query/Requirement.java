package airhacks.zdb.query;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/// Generated from the capability spec in [airhacks.zdb.query] — do not edit.
/// Marks the boundary method or test that realizes the given requirement statements.
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Requirement {

    /// One constant per statement id in the spec's `## Requirements`.
    enum Rn {
        /// When the application or an agent asks a question, the BC shall return the whole answer at once.
        R1_1("R1.1", "When the application or an agent asks a question, the BC shall return the whole answer at once."),
        /// The BC shall give in every answer the name and the kind of value of each column.
        R1_2("R1.2", "The BC shall give in every answer the name and the kind of value of each column."),
        /// The BC shall return for a question the rows that Derby gives for the same statement.
        R1_3("R1.3", "The BC shall return for a question the rows that Derby gives for the same statement."),
        /// When a question asks for an order, the BC shall return the rows in that order.
        R1_4("R1.4", "When a question asks for an order, the BC shall return the rows in that order."),
        /// When a question skips rows, the BC shall leave out that number of rows from the start of the answer.
        R1_5("R1.5", "When a question skips rows, the BC shall leave out that number of rows from the start of the answer."),
        /// When a question limits its rows, the BC shall return at most that number of rows.
        R1_6("R1.6", "When a question limits its rows, the BC shall return at most that number of rows."),
        /// If no row matches a question, then the BC shall return the columns with zero rows.
        R1_7("R1.7", "If no row matches a question, then the BC shall return the columns with zero rows."),
        /// When the application asks the same question again, the BC shall answer it anew.
        R1_8("R1.8", "When the application asks the same question again, the BC shall answer it anew."),
        /// The BC shall accept in a question columns and computed values to select.
        R2_1("R2.1", "The BC shall accept in a question columns and computed values to select."),
        /// The BC shall accept in a question a condition that the rows must meet.
        R2_2("R2.2", "The BC shall accept in a question a condition that the rows must meet."),
        /// The BC shall accept in a question inner, left, right and cross joins of tables.
        R2_3("R2.3", "The BC shall accept in a question inner, left, right and cross joins of tables."),
        /// The BC shall accept in a question groups of rows with a total for each group.
        R2_4("R2.4", "The BC shall accept in a question groups of rows with a total for each group."),
        /// The BC shall accept in a question a condition that the groups must meet.
        R2_5("R2.5", "The BC shall accept in a question a condition that the groups must meet."),
        /// The BC shall accept in a question the removal of duplicate rows.
        R2_6("R2.6", "The BC shall accept in a question the removal of duplicate rows."),
        /// The BC shall accept in a question a number for each row of the answer.
        R2_7("R2.7", "The BC shall accept in a question a number for each row of the answer."),
        /// The BC shall accept in a question the union, the difference and the intersection of two answers.
        R2_8("R2.8", "The BC shall accept in a question the union, the difference and the intersection of two answers."),
        /// The BC shall accept a question inside a question.
        R2_9("R2.9", "The BC shall accept a question inside a question."),
        /// The BC shall accept a list of values without a table as a question.
        R2_10("R2.10", "The BC shall accept a list of values without a table as a question."),
        /// The BC shall offer in a question every built-in function that the tests of Derby answer.
        R2_11("R2.11", "The BC shall offer in a question every built-in function that the tests of Derby answer."),
        /// When a question names a view, the BC shall answer in its place the question that the view stands for.
        R2_12("R2.12", "When a question names a view, the BC shall answer in its place the question that the view stands for."),
        /// When a question names a built-in table, the BC shall answer from the rows that the owner of that table gives.
        R2_13("R2.13", "When a question names a built-in table, the BC shall answer from the rows that the owner of that table gives."),
        /// When a question holds parameters, the BC shall use the given values in the order of the parameters.
        R3_1("R3.1", "When a question holds parameters, the BC shall use the given values in the order of the parameters."),
        /// If the application gives too few, too many or unfitting values for the parameters, then the BC shall reject the question with the error that Derby gives.
        R3_2("R3.2", "If the application gives too few, too many or unfitting values for the parameters, then the BC shall reject the question with the error that Derby gives."),
        /// If a question names a table, view, column or function that does not exist, then the BC shall reject it with the error that Derby gives.
        R4_1("R4.1", "If a question names a table, view, column or function that does not exist, then the BC shall reject it with the error that Derby gives."),
        /// If a statement is not a question, then the BC shall reject it with the error that Derby gives for a statement it does not support.
        R4_2("R4.2", "If a statement is not a question, then the BC shall reject it with the error that Derby gives for a statement it does not support."),
        /// If a statement uses something outside the SQL subset, then the BC shall reject it with the error that Derby gives for a statement it does not support.
        R4_3("R4.3", "If a statement uses something outside the SQL subset, then the BC shall reject it with the error that Derby gives for a statement it does not support."),
        /// If a computed value fails for a row, then the BC shall reject the question with the error that Derby gives.
        R4_4("R4.4", "If a computed value fails for a row, then the BC shall reject the question with the error that Derby gives."),
        /// If a computed value fails for a row, then the BC shall return no row of the answer.
        R4_5("R4.5", "If a computed value fails for a row, then the BC shall return no row of the answer."),
        /// If Derby rejects the same question, then the BC shall reject it with the error that Derby gives.
        R4_6("R4.6", "If Derby rejects the same question, then the BC shall reject it with the error that Derby gives."),
        /// While another unit of work holds the writer role, the BC shall answer a question without a wait.
        R5_1("R5.1", "While another unit of work holds the writer role, the BC shall answer a question without a wait."),
        /// The BC shall show a question only the confirmed changes of other units of work.
        R5_2("R5.2", "The BC shall show a question only the confirmed changes of other units of work."),
        /// The BC shall show a question the unfinished changes of its own unit of work.
        R5_3("R5.3", "The BC shall show a question the unfinished changes of its own unit of work."),
        /// When a question marks its rows for a later change, the BC shall take the writer role for its unit of work.
        R5_4("R5.4", "When a question marks its rows for a later change, the BC shall take the writer role for its unit of work."),
        /// When the application opens a cursor, the BC shall place the cursor before the first row of the answer.
        R6_1("R6.1", "When the application opens a cursor, the BC shall place the cursor before the first row of the answer."),
        /// When the application opens a cursor, the BC shall take the writer role for its unit of work.
        R6_2("R6.2", "When the application opens a cursor, the BC shall take the writer role for its unit of work."),
        /// When the application steps a cursor, the BC shall move the cursor to the next row and return that row.
        R6_3("R6.3", "When the application steps a cursor, the BC shall move the cursor to the next row and return that row."),
        /// If the application steps a cursor that has no next row, then the BC shall report that there are no more rows.
        R6_4("R6.4", "If the application steps a cursor that has no next row, then the BC shall report that there are no more rows."),
        /// When the application closes a cursor, the BC shall end the cursor.
        R6_5("R6.5", "When the application closes a cursor, the BC shall end the cursor."),
        /// When the unit of work of a cursor ends, the BC shall end the cursor.
        R6_6("R6.6", "When the unit of work of a cursor ends, the BC shall end the cursor."),
        /// When a session ends, the BC shall end every cursor of that session.
        R6_7("R6.7", "When a session ends, the BC shall end every cursor of that session."),
        /// If a cursor of the same name is open in the session, then the BC shall reject the request with the error that Derby gives.
        R6_8("R6.8", "If a cursor of the same name is open in the session, then the BC shall reject the request with the error that Derby gives."),
        /// If no open cursor of the name to step or to close exists, then the BC shall reject the request with the error that Derby gives.
        R6_9("R6.9", "If no open cursor of the name to step or to close exists, then the BC shall reject the request with the error that Derby gives."),
        /// If the wait for the writer role exceeds the wait limit, then the BC shall reject the request with Derby's lock-timeout error.
        R6_10("R6.10", "If the wait for the writer role exceeds the wait limit, then the BC shall reject the request with Derby's lock-timeout error."),
        /// If Derby rejects the same request to open a cursor, then the BC shall reject it with the error that Derby gives.
        R6_11("R6.11", "If Derby rejects the same request to open a cursor, then the BC shall reject it with the error that Derby gives."),
        /// When a question holds a hint that names an index, the BC shall read the table through that index.
        R7_1("R7.1", "When a question holds a hint that names an index, the BC shall read the table through that index."),
        /// When a question holds a hint that fixes the join order, the BC shall join the tables in the stated order.
        R7_2("R7.2", "When a question holds a hint that fixes the join order, the BC shall join the tables in the stated order."),
        /// The BC shall return the same rows for a question with a hint and without it.
        R7_3("R7.3", "The BC shall return the same rows for a question with a hint and without it."),
        /// If a hint names an index that does not exist, then the BC shall reject the question with the error that Derby gives.
        R7_4("R7.4", "If a hint names an index that does not exist, then the BC shall reject the question with the error that Derby gives.");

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
