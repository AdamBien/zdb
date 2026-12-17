package airhacks.zdb.transactions;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/// Generated from the capability spec in [airhacks.zdb.transactions] — do not edit.
/// Marks the boundary method or test that realizes the given requirement statements.
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Requirement {

    /// One constant per statement id in the spec's `## Requirements`.
    enum Rn {
        /// While a session has no open unit of work, when the application sends a statement, the BC shall start a unit of work.
        R1_1("R1.1", "While a session has no open unit of work, when the application sends a statement, the BC shall start a unit of work."),
        /// While a unit of work is open, the BC shall keep every change of its session in that unit of work.
        R1_2("R1.2", "While a unit of work is open, the BC shall keep every change of its session in that unit of work."),
        /// While a unit of work is open, the BC shall show the unit of work its own unfinished changes.
        R1_3("R1.3", "While a unit of work is open, the BC shall show the unit of work its own unfinished changes."),
        /// If a statement fails, then the BC shall undo the changes of that statement only.
        R1_4("R1.4", "If a statement fails, then the BC shall undo the changes of that statement only."),
        /// If a session ends while its unit of work is open, then the BC shall undo every change of that unit of work.
        R1_5("R1.5", "If a session ends while its unit of work is open, then the BC shall undo every change of that unit of work."),
        /// While the application has made no confirmation choice, the BC shall keep statement confirmation on.
        R2_1("R2.1", "While the application has made no confirmation choice, the BC shall keep statement confirmation on."),
        /// While statement confirmation is on, the BC shall confirm the unit of work after every statement.
        R2_2("R2.2", "While statement confirmation is on, the BC shall confirm the unit of work after every statement."),
        /// When the application switches statement confirmation off, the BC shall keep each unit of work open until `confirm-work` or `undo-work` ends it.
        R2_3("R2.3", "When the application switches statement confirmation off, the BC shall keep each unit of work open until `confirm-work` or `undo-work` ends it."),
        /// When the application switches statement confirmation on, the BC shall confirm every later statement of the session by itself.
        R2_4("R2.4", "When the application switches statement confirmation on, the BC shall confirm every later statement of the session by itself."),
        /// If the confirmation choice is neither on nor off, then the BC shall reject the request with the error that Derby gives.
        R2_5("R2.5", "If the confirmation choice is neither on nor off, then the BC shall reject the request with the error that Derby gives."),
        /// When the application confirms its unit of work, the BC shall make every change of it visible to all other units of work at once.
        R3_1("R3.1", "When the application confirms its unit of work, the BC shall make every change of it visible to all other units of work at once."),
        /// When the application confirms its unit of work, the BC shall hand every change of it to `recovery` as confirmed.
        R3_2("R3.2", "When the application confirms its unit of work, the BC shall hand every change of it to `recovery` as confirmed."),
        /// When the application confirms its unit of work, the BC shall end the unit of work.
        R3_3("R3.3", "When the application confirms its unit of work, the BC shall end the unit of work."),
        /// If `recovery` cannot make the changes durable, then the BC shall leave the unit of work unconfirmed.
        R3_4("R3.4", "If `recovery` cannot make the changes durable, then the BC shall leave the unit of work unconfirmed."),
        /// If `recovery` cannot make the changes durable, then the BC shall give the response that `recovery` states.
        R3_5("R3.5", "If `recovery` cannot make the changes durable, then the BC shall give the response that `recovery` states."),
        /// If the application confirms a unit of work without changes, then the BC shall report success and change nothing.
        R3_6("R3.6", "If the application confirms a unit of work without changes, then the BC shall report success and change nothing."),
        /// If the application confirms while no unit of work is open, then the BC shall report success and change nothing.
        R3_7("R3.7", "If the application confirms while no unit of work is open, then the BC shall report success and change nothing."),
        /// When the application undoes its unit of work, the BC shall undo every change of it.
        R4_1("R4.1", "When the application undoes its unit of work, the BC shall undo every change of it."),
        /// When the application undoes its unit of work, the BC shall end the unit of work.
        R4_2("R4.2", "When the application undoes its unit of work, the BC shall end the unit of work."),
        /// If the application undoes while no unit of work is open, then the BC shall report success and change nothing.
        R4_3("R4.3", "If the application undoes while no unit of work is open, then the BC shall report success and change nothing."),
        /// When the application sets a savepoint with a name, the BC shall keep the savepoint in the unit of work.
        R5_1("R5.1", "When the application sets a savepoint with a name, the BC shall keep the savepoint in the unit of work."),
        /// When the application undoes to a savepoint, the BC shall undo every change to rows and definitions made since that savepoint.
        R5_2("R5.2", "When the application undoes to a savepoint, the BC shall undo every change to rows and definitions made since that savepoint."),
        /// When the application undoes to a savepoint, the BC shall keep every change that the unit of work made before that savepoint.
        R5_3("R5.3", "When the application undoes to a savepoint, the BC shall keep every change that the unit of work made before that savepoint."),
        /// When the application undoes to a savepoint, the BC shall end every savepoint set after it.
        R5_4("R5.4", "When the application undoes to a savepoint, the BC shall end every savepoint set after it."),
        /// When the application releases a savepoint, the BC shall end that savepoint and keep every change.
        R5_5("R5.5", "When the application releases a savepoint, the BC shall end that savepoint and keep every change."),
        /// When a unit of work ends, the BC shall end every savepoint of it.
        R5_6("R5.6", "When a unit of work ends, the BC shall end every savepoint of it."),
        /// If no savepoint of the name to undo to or to release exists, then the BC shall reject the request with the error that Derby gives.
        R5_7("R5.7", "If no savepoint of the name to undo to or to release exists, then the BC shall reject the request with the error that Derby gives."),
        /// If Derby rejects the same savepoint name in the same place, then the BC shall reject the request with the error that Derby gives.
        R5_8("R5.8", "If Derby rejects the same savepoint name in the same place, then the BC shall reject the request with the error that Derby gives."),
        /// When a unit of work makes its first change, the BC shall give it the writer role.
        R6_1("R6.1", "When a unit of work makes its first change, the BC shall give it the writer role."),
        /// While a unit of work holds the writer role, the BC shall make every other unit of work that needs the writer role wait.
        R6_2("R6.2", "While a unit of work holds the writer role, the BC shall make every other unit of work that needs the writer role wait."),
        /// When the unit of work that holds the writer role ends, the BC shall free the writer role.
        R6_3("R6.3", "When the unit of work that holds the writer role ends, the BC shall free the writer role."),
        /// If a unit of work waits longer than the wait limit, then the BC shall reject its statement with Derby's lock-timeout error.
        R6_4("R6.4", "If a unit of work waits longer than the wait limit, then the BC shall reject its statement with Derby's lock-timeout error."),
        /// If the BC rejects a statement for the wait limit, then the BC shall keep the unit of work of that statement open.
        R6_5("R6.5", "If the BC rejects a statement for the wait limit, then the BC shall keep the unit of work of that statement open."),
        /// While the application has configured no wait limit, the BC shall use a wait limit of 60 seconds.
        R6_6("R6.6", "While the application has configured no wait limit, the BC shall use a wait limit of 60 seconds."),
        /// While the application has configured a wait limit, the BC shall use the configured wait limit.
        R6_7("R6.7", "While the application has configured a wait limit, the BC shall use the configured wait limit."),
        /// If the configured wait limit is not a whole number of seconds greater than 0, then the BC shall start no session.
        R6_8("R6.8", "If the configured wait limit is not a whole number of seconds greater than 0, then the BC shall start no session."),
        /// If the configured wait limit is not a whole number of seconds greater than 0, then the BC shall name the invalid value in the rejection.
        R6_9("R6.9", "If the configured wait limit is not a whole number of seconds greater than 0, then the BC shall name the invalid value in the rejection."),
        /// While another unit of work holds the writer role, the BC shall answer a question without a wait.
        R7_1("R7.1", "While another unit of work holds the writer role, the BC shall answer a question without a wait."),
        /// The BC shall show a unit of work only the confirmed changes of other units of work.
        R7_2("R7.2", "The BC shall show a unit of work only the confirmed changes of other units of work."),
        /// When another unit of work confirms between two questions of a unit of work, the BC shall show its changes to the second question.
        R7_3("R7.3", "When another unit of work confirms between two questions of a unit of work, the BC shall show its changes to the second question."),
        /// When the application locks a table in exclusive mode, the BC shall give the writer role to its unit of work.
        R8_1("R8.1", "When the application locks a table in exclusive mode, the BC shall give the writer role to its unit of work."),
        /// When the application locks a table in share mode, the BC shall accept the request and change nothing.
        R8_2("R8.2", "When the application locks a table in share mode, the BC shall accept the request and change nothing."),
        /// When a question marks its rows for a later change, the BC shall give the writer role to its unit of work.
        R8_3("R8.3", "When a question marks its rows for a later change, the BC shall give the writer role to its unit of work."),
        /// If the table to lock does not exist, then the BC shall reject the request with the error that Derby gives.
        R8_4("R8.4", "If the table to lock does not exist, then the BC shall reject the request with the error that Derby gives."),
        /// When the application asks for the isolation level read committed, the BC shall accept the request.
        R9_1("R9.1", "When the application asks for the isolation level read committed, the BC shall accept the request."),
        /// If the application asks for an isolation level other than read committed, then the BC shall reject the request as not supported.
        R9_2("R9.2", "If the application asks for an isolation level other than read committed, then the BC shall reject the request as not supported."),
        /// While a unit of work holds the writer role, the BC shall show one row for the writer role in Derby's built-in table for locks.
        R10_1("R10.1", "While a unit of work holds the writer role, the BC shall show one row for the writer role in Derby's built-in table for locks."),
        /// While a unit of work holds an exclusive table lock, the BC shall show one row for that lock in Derby's built-in table for locks.
        R10_2("R10.2", "While a unit of work holds an exclusive table lock, the BC shall show one row for that lock in Derby's built-in table for locks."),
        /// The BC shall show no row for a share lock and no row for a lock on a row.
        R10_3("R10.3", "The BC shall show no row for a share lock and no row for a lock on a row."),
        /// While a unit of work is open, the BC shall show it in Derby's built-in table for running units of work.
        R10_4("R10.4", "While a unit of work is open, the BC shall show it in Derby's built-in table for running units of work.");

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
