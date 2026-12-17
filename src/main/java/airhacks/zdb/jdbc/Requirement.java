package airhacks.zdb.jdbc;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/// Generated from the capability spec in [airhacks.zdb.jdbc] — do not edit.
/// Marks the boundary method or test that realizes the given requirement statements.
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Requirement {

    /// One constant per statement id in the spec's `## Requirements`.
    enum Rn {
        /// When the application opens a connection to a database that is not running, the BC shall start that database through `recovery`.
        R1_1("R1.1", "When the application opens a connection to a database that is not running, the BC shall start that database through `recovery`."),
        /// When the application opens a connection, the BC shall open one session on the named database for that connection.
        R1_2("R1.2", "When the application opens a connection, the BC shall open one session on the named database for that connection."),
        /// When the BC opens a connection, the BC shall return it in the state that `sessions` gives a new session.
        R1_3("R1.3", "When the BC opens a connection, the BC shall return it in the state that `sessions` gives a new session."),
        /// When the address names a running database, the BC shall connect to it without a new start.
        R1_4("R1.4", "When the address names a running database, the BC shall connect to it without a new start."),
        /// While several connections are open on one database, the BC shall give each connection a session of its own.
        R1_5("R1.5", "While several connections are open on one database, the BC shall give each connection a session of its own."),
        /// When the address has `create=true` and the database does not exist, the BC shall create the database, start it and connect.
        R1_6("R1.6", "When the address has `create=true` and the database does not exist, the BC shall create the database, start it and connect."),
        /// When the address has `create=true` and the database exists or runs, the BC shall connect to it.
        R1_7("R1.7", "When the address has `create=true` and the database exists or runs, the BC shall connect to it."),
        /// When the address has `create=true` and the database exists or runs, the BC shall add Derby's note that no database was created.
        R1_8("R1.8", "When the address has `create=true` and the database exists or runs, the BC shall add Derby's note that no database was created."),
        /// If the database does not exist and the address has no `create=true`, then the BC shall reject the connection with Derby's "database not found" error.
        R1_9("R1.9", "If the database does not exist and the address has no `create=true`, then the BC shall reject the connection with Derby's \"database not found\" error."),
        /// If the BC rejects a connection for a database that does not exist, then the BC shall create nothing.
        R1_10("R1.10", "If the BC rejects a connection for a database that does not exist, then the BC shall create nothing."),
        /// If `recovery` rejects the start of the database, then the BC shall reject the connection with the error that `recovery` gives.
        R1_11("R1.11", "If `recovery` rejects the start of the database, then the BC shall reject the connection with the error that `recovery` gives."),
        /// When the address is `jdbc:zdb:memory:` with a name, the BC shall address the database without storage of that name.
        R2_1("R2.1", "When the address is `jdbc:zdb:memory:` with a name, the BC shall address the database without storage of that name."),
        /// When the address is `jdbc:zdb:` with a place on host storage, the BC shall address the database at that place.
        R2_2("R2.2", "When the address is `jdbc:zdb:` with a place on host storage, the BC shall address the database at that place."),
        /// The BC shall read every part of the address after a `;` as an attribute.
        R2_3("R2.3", "The BC shall read every part of the address after a `;` as an attribute."),
        /// If the address has another prefix than `jdbc:zdb:`, then the BC shall decline it as not zdb's, without an error.
        R2_4("R2.4", "If the address has another prefix than `jdbc:zdb:`, then the BC shall decline it as not zdb's, without an error."),
        /// If the address has the prefix `jdbc:zdb:` and no name or place, then the BC shall reject it with Derby's error.
        R2_5("R2.5", "If the address has the prefix `jdbc:zdb:` and no name or place, then the BC shall reject it with Derby's error."),
        /// If the address has an attribute other than `create=true`, then the BC shall ignore that attribute.
        R2_6("R2.6", "If the address has an attribute other than `create=true`, then the BC shall ignore that attribute."),
        /// If the address has `shutdown=true`, then the BC shall leave the database running.
        R2_7("R2.7", "If the address has `shutdown=true`, then the BC shall leave the database running."),
        /// When the application switches statement confirmation on or off, the BC shall do what `sessions` states for the session of the connection.
        R3_1("R3.1", "When the application switches statement confirmation on or off, the BC shall do what `sessions` states for the session of the connection."),
        /// When the application sends a statement, the BC shall run it in the session of the connection with the given values.
        R4_1("R4.1", "When the application sends a statement, the BC shall run it in the session of the connection with the given values."),
        /// When the application sends a statement, the BC shall return the answer that `sessions` states for it.
        R4_2("R4.2", "When the application sends a statement, the BC shall return the answer that `sessions` states for it."),
        /// The BC shall give with every answer the notes that Derby gives for the statement.
        R4_3("R4.3", "The BC shall give with every answer the notes that Derby gives for the statement."),
        /// If the statement is invalid or fails, then the BC shall give the error that `sessions` states, with Derby's SQL state and text.
        R4_4("R4.4", "If the statement is invalid or fails, then the BC shall give the error that `sessions` states, with Derby's SQL state and text."),
        /// When the statement confirms or undoes work, uses a savepoint, locks a table or asks for an isolation level, the BC shall do what `sessions` states.
        R4_5("R4.5", "When the statement confirms or undoes work, uses a savepoint, locks a table or asks for an isolation level, the BC shall do what `sessions` states."),
        /// When the statement changes or removes the current row of a cursor of the connection, the BC shall do what `sessions` states.
        R4_6("R4.6", "When the statement changes or removes the current row of a cursor of the connection, the BC shall do what `sessions` states."),
        /// When the application steps through the answer to a question, the BC shall return the next row.
        R5_1("R5.1", "When the application steps through the answer to a question, the BC shall return the next row."),
        /// The BC shall return the rows of an answer in the order and number that `query` answers, without a limit.
        R5_2("R5.2", "The BC shall return the rows of an answer in the order and number that `query` answers, without a limit."),
        /// When the application steps behind the last row, the BC shall answer that the answer has no more rows.
        R5_3("R5.3", "When the application steps behind the last row, the BC shall answer that the answer has no more rows."),
        /// When a question has no rows, the BC shall return its column names and no rows.
        R5_4("R5.4", "When a question has no rows, the BC shall return its column names and no rows."),
        /// When the application sends a batch of statements, the BC shall run them in the order of the batch.
        R6_1("R6.1", "When the application sends a batch of statements, the BC shall run them in the order of the batch."),
        /// When the application sends one statement with several value sets, the BC shall run the statement once for each value set, in their order.
        R6_2("R6.2", "When the application sends one statement with several value sets, the BC shall run the statement once for each value set, in their order."),
        /// When every entry of a batch succeeds, the BC shall return the number of rows of each entry.
        R6_3("R6.3", "When every entry of a batch succeeds, the BC shall return the number of rows of each entry."),
        /// If an entry of a batch fails, then the BC shall run no later entry.
        R6_4("R6.4", "If an entry of a batch fails, then the BC shall run no later entry."),
        /// If an entry of a batch fails, then the BC shall report the failure with the number of rows of each earlier entry.
        R6_5("R6.5", "If an entry of a batch fails, then the BC shall report the failure with the number of rows of each earlier entry."),
        /// While statement confirmation is on, if an entry of a batch fails, then the BC shall keep the changes of the earlier entries.
        R6_6("R6.6", "While statement confirmation is on, if an entry of a batch fails, then the BC shall keep the changes of the earlier entries."),
        /// While statement confirmation is off, if an entry of a batch fails, then the BC shall leave the changes of the earlier entries unconfirmed.
        R6_7("R6.7", "While statement confirmation is off, if an entry of a batch fails, then the BC shall leave the changes of the earlier entries unconfirmed."),
        /// If an entry of a batch is a question, then the BC shall reject the batch.
        R6_8("R6.8", "If an entry of a batch is a question, then the BC shall reject the batch."),
        /// If a batch has no entry, then the BC shall reject the batch.
        R6_9("R6.9", "If a batch has no entry, then the BC shall reject the batch."),
        /// When the application confirms the work of the connection, the BC shall confirm the unit of work of its session as `sessions` states.
        R7_1("R7.1", "When the application confirms the work of the connection, the BC shall confirm the unit of work of its session as `sessions` states."),
        /// When the application undoes the work of the connection, the BC shall undo the unit of work of its session as `sessions` states.
        R7_2("R7.2", "When the application undoes the work of the connection, the BC shall undo the unit of work of its session as `sessions` states."),
        /// When the application sets a savepoint, the BC shall do what `transactions` states for the session of the connection.
        R8_1("R8.1", "When the application sets a savepoint, the BC shall do what `transactions` states for the session of the connection."),
        /// When the application releases a savepoint, the BC shall do what `transactions` states.
        R8_2("R8.2", "When the application releases a savepoint, the BC shall do what `transactions` states."),
        /// When the application undoes to a savepoint, the BC shall do what `transactions` states.
        R8_3("R8.3", "When the application undoes to a savepoint, the BC shall do what `transactions` states."),
        /// If a savepoint request is invalid, then the BC shall give the error that `transactions` states.
        R8_4("R8.4", "If a savepoint request is invalid, then the BC shall give the error that `transactions` states."),
        /// When the application asks what exists, the BC shall answer with the rows and columns that Derby's tests record or expect for that request.
        R9_1("R9.1", "When the application asks what exists, the BC shall answer with the rows and columns that Derby's tests record or expect for that request."),
        /// The BC shall read every such answer from the built-in tables of `schema`.
        R9_2("R9.2", "The BC shall read every such answer from the built-in tables of `schema`."),
        /// If none of Derby's tests answers the request, then the BC shall reject it as not supported.
        R9_3("R9.3", "If none of Derby's tests answers the request, then the BC shall reject it as not supported."),
        /// When the application closes a connection, the BC shall close its session as `sessions` states.
        R10_1("R10.1", "When the application closes a connection, the BC shall close its session as `sessions` states."),
        /// When the application closes a connection, the BC shall report success.
        R10_2("R10.2", "When the application closes a connection, the BC shall report success."),
        /// If the application closes a connection that is closed, then the BC shall report success and change nothing.
        R10_3("R10.3", "If the application closes a connection that is closed, then the BC shall report success and change nothing."),
        /// If a request other than a close arrives on a closed connection, then the BC shall reject it with Derby's ended-connection error.
        R10_4("R10.4", "If a request other than a close arrives on a closed connection, then the BC shall reject it with Derby's ended-connection error."),
        /// If a request arrives after the stop of the database of the connection, then the BC shall reject it with Derby's ended-connection error.
        R10_5("R10.5", "If a request arrives after the stop of the database of the connection, then the BC shall reject it with Derby's ended-connection error."),
        /// While the application neither closes a connection nor stops its database, the BC shall keep the connection open.
        R10_6("R10.6", "While the application neither closes a connection nor stops its database, the BC shall keep the connection open."),
        /// When the application closes the last connection of a database, the BC shall leave the database running.
        R10_7("R10.7", "When the application closes the last connection of a database, the BC shall leave the database running."),
        /// If the application makes a request of the platform's interface that zdb has no functionality for, then the BC shall reject it with the platform's "feature not supported" error.
        R11_1("R11.1", "If the application makes a request of the platform's interface that zdb has no functionality for, then the BC shall reject it with the platform's \"feature not supported\" error."),
        /// If the BC rejects a request as not supported, then the BC shall keep the connection open.
        R11_2("R11.2", "If the BC rejects a request as not supported, then the BC shall keep the connection open."),
        /// If the BC rejects a request as not supported, then the BC shall leave the unit of work of the connection unchanged.
        R11_3("R11.3", "If the BC rejects a request as not supported, then the BC shall leave the unit of work of the connection unchanged."),
        /// When the application ends, the BC shall stop through `recovery` every database that a connection started.
        R12_1("R12.1", "When the application ends, the BC shall stop through `recovery` every database that a connection started."),
        /// When the application ends, the BC shall leave alone every database that the application started through `recovery` itself.
        R12_2("R12.2", "When the application ends, the BC shall leave alone every database that the application started through `recovery` itself.");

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
