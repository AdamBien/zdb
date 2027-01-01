package airhacks.zdb.sessions;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/// Generated from the capability spec in [airhacks.zdb.sessions] — do not edit.
/// Marks the boundary method or test that realizes the given requirement statements.
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Requirement {

    /// One constant per statement id in the spec's `## Requirements`.
    enum Rn {
        /// When the application opens a session on a running database, the BC shall return a session on that database.
        R1_1("R1.1", "When the application opens a session on a running database, the BC shall return a session on that database."),
        /// When the BC opens a session, the BC shall give it no open unit of work.
        R1_2("R1.2", "When the BC opens a session, the BC shall give it no open unit of work."),
        /// When the BC opens a session, the BC shall switch its statement confirmation on.
        R1_3("R1.3", "When the BC opens a session, the BC shall switch its statement confirmation on."),
        /// When the BC opens a session, the BC shall set its current schema to `APP`.
        R1_4("R1.4", "When the BC opens a session, the BC shall set its current schema to `APP`."),
        /// If the database is not running, then the BC shall reject the request with an error of zdb that names the database.
        R1_5("R1.5", "If the database is not running, then the BC shall reject the request with an error of zdb that names the database."),
        /// While several sessions are open on one database, the BC shall keep the state of each session apart from the others.
        R1_6("R1.6", "While several sessions are open on one database, the BC shall keep the state of each session apart from the others."),
        /// The BC shall open a session on a running database however many sessions are open on it.
        R1_7("R1.7", "The BC shall open a session on a running database however many sessions are open on it."),
        /// When the application switches statement confirmation off, the BC shall keep the changes of later statements unconfirmed until the application confirms them.
        R2_1("R2.1", "When the application switches statement confirmation off, the BC shall keep the changes of later statements unconfirmed until the application confirms them."),
        /// When the application switches statement confirmation on, the BC shall confirm every later statement of the session by itself.
        R2_2("R2.2", "When the application switches statement confirmation on, the BC shall confirm every later statement of the session by itself."),
        /// When the application switches statement confirmation, the BC shall do for the open unit of work what `transactions` states.
        R2_3("R2.3", "When the application switches statement confirmation, the BC shall do for the open unit of work what `transactions` states."),
        /// When the application sends a statement, the BC shall run it in the unit of work of the session.
        R3_1("R3.1", "When the application sends a statement, the BC shall run it in the unit of work of the session."),
        /// When the application sends a question, the BC shall return the rows that `query` answers, with their column names.
        R3_2("R3.2", "When the application sends a question, the BC shall return the rows that `query` answers, with their column names."),
        /// When a question has no rows, the BC shall return its column names and no rows.
        R3_3("R3.3", "When a question has no rows, the BC shall return its column names and no rows."),
        /// When the application sends a statement that adds, changes or removes rows, the BC shall return the number of those rows.
        R3_4("R3.4", "When the application sends a statement that adds, changes or removes rows, the BC shall return the number of those rows."),
        /// When the application sends any other statement, the BC shall return an answer without rows and without a number of rows.
        R3_5("R3.5", "When the application sends any other statement, the BC shall return an answer without rows and without a number of rows."),
        /// The BC shall return with every answer the notes that Derby gives for the statement.
        R3_6("R3.6", "The BC shall return with every answer the notes that Derby gives for the statement."),
        /// When a statement has `?` marks, the BC shall use the given values in the order of the marks.
        R3_7("R3.7", "When a statement has `?` marks, the BC shall use the given values in the order of the marks."),
        /// The BC shall accept values for a question and for a statement that adds, changes or removes rows.
        R3_8("R3.8", "The BC shall accept values for a question and for a statement that adds, changes or removes rows."),
        /// When the application sends the same statement again, the BC shall run it again.
        R3_9("R3.9", "When the application sends the same statement again, the BC shall run it again."),
        /// When a statement arrives while another statement of the same session runs, the BC shall run it after the first one ends.
        R3_10("R3.10", "When a statement arrives while another statement of the same session runs, the BC shall run it after the first one ends."),

        R3_11("R3.11", "The BC shall read keywords and unquoted names the same way in every locale of the application."),
        /// When the statement defines, changes or removes a definition, the BC shall do what `schema` states for that statement.
        R4_1("R4.1", "When the statement defines, changes or removes a definition, the BC shall do what `schema` states for that statement."),
        /// When the statement adds, changes or removes rows, the BC shall do what `rows` states for that statement.
        R4_2("R4.2", "When the statement adds, changes or removes rows, the BC shall do what `rows` states for that statement."),
        /// When the statement confirms or undoes the work of the session, the BC shall do what `transactions` states.
        R4_3("R4.3", "When the statement confirms or undoes the work of the session, the BC shall do what `transactions` states."),
        /// When the statement sets, releases or undoes to a savepoint, the BC shall do what `transactions` states.
        R4_4("R4.4", "When the statement sets, releases or undoes to a savepoint, the BC shall do what `transactions` states."),
        /// When the statement locks a table or asks for an isolation level, the BC shall do what `transactions` states.
        R4_5("R4.5", "When the statement locks a table or asks for an isolation level, the BC shall do what `transactions` states."),
        /// When the statement changes or removes the current row of a cursor of the session, the BC shall do what `rows` states.
        R4_6("R4.6", "When the statement changes or removes the current row of a cursor of the session, the BC shall do what `rows` states."),
        /// When the statement declares a temporary table, the BC shall keep that table for this session only.
        R4_7("R4.7", "When the statement declares a temporary table, the BC shall keep that table for this session only."),
        /// When the application sends `SET SCHEMA`, the BC shall make that schema the current schema of the session.
        R5_1("R5.1", "When the application sends `SET SCHEMA`, the BC shall make that schema the current schema of the session."),
        /// The BC shall resolve every unqualified name of a statement in the current schema of its session, whatever the kind of statement.
        R5_2("R5.2", "The BC shall resolve every unqualified name of a statement in the current schema of its session, whatever the kind of statement."),
        /// If the statement text is empty, then the BC shall reject the statement with Derby's syntax error.
        R6_1("R6.1", "If the statement text is empty, then the BC shall reject the statement with Derby's syntax error."),
        /// If the text holds more than one statement, then the BC shall reject it with Derby's syntax error.
        R6_2("R6.2", "If the text holds more than one statement, then the BC shall reject it with Derby's syntax error."),
        /// If the statement is outside the SQL subset, then the BC shall reject it with the error that the capability for its kind gives.
        R6_3("R6.3", "If the statement is outside the SQL subset, then the BC shall reject it with the error that the capability for its kind gives."),
        /// If the number of values differs from the number of `?` marks, then the BC shall reject the statement with Derby's error.
        R6_4("R6.4", "If the number of values differs from the number of `?` marks, then the BC shall reject the statement with Derby's error."),
        /// If a statement fails, then the BC shall return the error that Derby gives, with its SQL state and its text.
        R6_5("R6.5", "If a statement fails, then the BC shall return the error that Derby gives, with its SQL state and its text."),
        /// If a statement fails, then the BC shall keep no change of that statement.
        R6_6("R6.6", "If a statement fails, then the BC shall keep no change of that statement."),
        /// If a statement fails, then the BC shall leave the unit of work of the session open.
        R6_7("R6.7", "If a statement fails, then the BC shall leave the unit of work of the session open."),
        /// When the application opens a named cursor on a question, the BC shall open it as `query` states, with the given values.
        R7_1("R7.1", "When the application opens a named cursor on a question, the BC shall open it as `query` states, with the given values."),
        /// When the application steps a cursor that has a next row, the BC shall return that row.
        R7_2("R7.2", "When the application steps a cursor that has a next row, the BC shall return that row."),
        /// When the application steps a cursor behind its last row, the BC shall answer that the cursor has no more rows.
        R7_3("R7.3", "When the application steps a cursor behind its last row, the BC shall answer that the cursor has no more rows."),
        /// When the application closes a named cursor, the BC shall end that cursor.
        R7_4("R7.4", "When the application closes a named cursor, the BC shall end that cursor."),
        /// If a request for a cursor is invalid or fails, then the BC shall give the response that `query` states.
        R7_5("R7.5", "If a request for a cursor is invalid or fails, then the BC shall give the response that `query` states."),
        /// When the application closes a session, the BC shall undo the open unit of work of that session.
        R8_1("R8.1", "When the application closes a session, the BC shall undo the open unit of work of that session."),
        /// When the application closes a session, the BC shall end every cursor of that session.
        R8_2("R8.2", "When the application closes a session, the BC shall end every cursor of that session."),
        /// When the application closes a session, the BC shall remove every temporary table of that session with its rows.
        R8_3("R8.3", "When the application closes a session, the BC shall remove every temporary table of that session with its rows."),
        /// When the application closes a session, the BC shall report success.
        R8_4("R8.4", "When the application closes a session, the BC shall report success."),
        /// If the application closes a session that is closed, then the BC shall report success and change nothing.
        R8_5("R8.5", "If the application closes a session that is closed, then the BC shall report success and change nothing."),
        /// If a request other than a close arrives for a closed session, then the BC shall reject it with Derby's ended-connection error.
        R8_6("R8.6", "If a request other than a close arrives for a closed session, then the BC shall reject it with Derby's ended-connection error."),
        /// If a request arrives after the stop of its database, then the BC shall reject it with Derby's ended-connection error.
        R8_7("R8.7", "If a request arrives after the stop of its database, then the BC shall reject it with Derby's ended-connection error."),
        /// While the application neither closes a session nor stops its database, the BC shall keep the session open.
        R8_8("R8.8", "While the application neither closes a session nor stops its database, the BC shall keep the session open."),
        /// When the BC has run a statement or opened a named cursor, the BC shall emit an event that names the database and the kind of the statement.
        R9_1("R9.1", "When the BC has run a statement or opened a named cursor, the BC shall emit an event that names the database and the kind of the statement."),
        /// When the BC has run a statement, the BC shall give its event the number of rows that the answer holds or that the statement added, changed or removed.
        R9_2("R9.2", "When the BC has run a statement, the BC shall give its event the number of rows that the answer holds or that the statement added, changed or removed."),
        /// If the BC rejects a statement, then the BC shall give its event the outcome `rejected` and the SQL state of the error.
        R9_3("R9.3", "If the BC rejects a statement, then the BC shall give its event the outcome `rejected` and the SQL state of the error."),
        /// If the first word of a statement starts no statement of the SQL subset, then the BC shall give its event the kind `OTHER`.
        R9_4("R9.4", "If the first word of a statement starts no statement of the SQL subset, then the BC shall give its event the kind `OTHER`."),
        /// The BC shall leave the text of the statement, its values and the text of its error out of the event that R9.1 states.
        R9_5("R9.5", "The BC shall leave the text of the statement, its values and the text of its error out of the event that R9.1 states."),
        /// Where a recording asks for statement texts, when the BC has run a statement or opened a named cursor, the BC shall emit a text event that holds the statement as the application sent it.
        R10_1("R10.1", "Where a recording asks for statement texts, when the BC has run a statement or opened a named cursor, the BC shall emit a text event that holds the statement as the application sent it."),
        /// Where no recording asks for statement texts, the BC shall emit no text event.
        R10_2("R10.2", "Where no recording asks for statement texts, the BC shall emit no text event."),
        /// The BC shall give a text event the database, the kind, the outcome and the SQL state of its statement.
        R10_3("R10.3", "The BC shall give a text event the database, the kind, the outcome and the SQL state of its statement."),
        /// The BC shall leave the values for `?` marks out of a text event.
        R10_4("R10.4", "The BC shall leave the values for `?` marks out of a text event."),
        /// Where a recording states a shortest duration, the BC shall emit a text event only for a statement that ran at least that long.
        R10_5("R10.5", "Where a recording states a shortest duration, the BC shall emit a text event only for a statement that ran at least that long.");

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
