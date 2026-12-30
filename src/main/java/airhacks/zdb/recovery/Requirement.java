package airhacks.zdb.recovery;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/// Generated from the capability spec in [airhacks.zdb.recovery] — do not edit.
/// Marks the boundary method or test that realizes the given requirement statements.
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Requirement {

    /// One constant per statement id in the spec's `## Requirements`.
    enum Rn {
        /// When the application starts a database at a place that holds none, the BC shall create a new, empty database there.
        R1_1("R1.1", "When the application starts a database at a place that holds none, the BC shall create a new, empty database there."),
        /// When the application starts a database at a place that holds one, the BC shall restore the last confirmed state of that database.
        R1_2("R1.2", "When the application starts a database at a place that holds one, the BC shall restore the last confirmed state of that database."),
        /// When a start succeeds, the BC shall return the running database, ready for sessions.
        R1_3("R1.3", "When a start succeeds, the BC shall return the running database, ready for sessions."),
        /// When a start creates a database, the BC shall return the note "new".
        R1_4("R1.4", "When a start creates a database, the BC shall return the note \"new\"."),
        /// When the application starts a database that it stopped before, the BC shall return the note "stopped in order".
        R1_5("R1.5", "When the application starts a database that it stopped before, the BC shall return the note \"stopped in order\"."),
        /// When the application starts a database that it did not stop before, the BC shall return the note "recovered after a crash".
        R1_6("R1.6", "When the application starts a database that it did not stop before, the BC shall return the note \"recovered after a crash\"."),
        /// When the application starts a database that it already has running, the BC shall return the running database with the note "already running".
        R1_7("R1.7", "When the application starts a database that it already has running, the BC shall return the running database with the note \"already running\"."),
        /// When the application starts a database that it already has running, the BC shall restore nothing again.
        R1_8("R1.8", "When the application starts a database that it already has running, the BC shall restore nothing again."),
        /// When the application starts a database that an older version of zdb stored, the BC shall start it.
        R1_9("R1.9", "When the application starts a database that an older version of zdb stored, the BC shall start it."),
        /// The BC shall show after a start every change that the BC reported as confirmed before.
        R2_1("R2.1", "The BC shall show after a start every change that the BC reported as confirmed before."),
        /// The BC shall show after a start no trace of a unit of work that was unfinished at the last stop or crash.
        R2_2("R2.2", "The BC shall show after a start no trace of a unit of work that was unfinished at the last stop or crash."),
        /// When the application ends without a stop of the database, the BC shall restore at the next start the state that a stop leaves.
        R2_3("R2.3", "When the application ends without a stop of the database, the BC shall restore at the next start the state that a stop leaves."),
        /// If the last write before a crash is incomplete, then the BC shall drop that write at the start without a report.
        R2_4("R2.4", "If the last write before a crash is incomplete, then the BC shall drop that write at the start without a report."),
        /// When `transactions` hands over the changes of a unit of work, the BC shall make them durable on host storage.
        R3_1("R3.1", "When `transactions` hands over the changes of a unit of work, the BC shall make them durable on host storage."),
        /// The BC shall report a unit of work as confirmed only after host storage holds its changes.
        R3_2("R3.2", "The BC shall report a unit of work as confirmed only after host storage holds its changes."),
        /// If host storage fails or is full during a confirmation, then the BC shall reject the confirmation with an error that names the storage failure.
        R3_3("R3.3", "If host storage fails or is full during a confirmation, then the BC shall reject the confirmation with an error that names the storage failure."),
        /// If the BC rejects a confirmation, then the BC shall leave the unit of work open.
        R3_4("R3.4", "If the BC rejects a confirmation, then the BC shall leave the unit of work open."),
        /// If the BC rejects a confirmation, then the BC shall keep the database running.
        R3_5("R3.5", "If the BC rejects a confirmation, then the BC shall keep the database running."),
        /// When the application starts a database under a name without a place, the BC shall start a database that keeps nothing on host storage.
        R4_1("R4.1", "When the application starts a database under a name without a place, the BC shall start a database that keeps nothing on host storage."),
        /// While a database has no storage, the BC shall report a unit of work as confirmed at once.
        R4_2("R4.2", "While a database has no storage, the BC shall report a unit of work as confirmed at once."),
        /// When the application stops a database without storage, the BC shall discard it.
        R4_3("R4.3", "When the application stops a database without storage, the BC shall discard it."),
        /// When the application starts a database without storage under the name of a discarded one, the BC shall start a new, empty database.
        R4_4("R4.4", "When the application starts a database without storage under the name of a discarded one, the BC shall start a new, empty database."),
        /// When the application asks for a backup copy, the BC shall write to the stated place every change confirmed at the moment of the request.
        R5_1("R5.1", "When the application asks for a backup copy, the BC shall write to the stated place every change confirmed at the moment of the request."),
        /// The BC shall leave out of a backup copy the changes of every unfinished unit of work.
        R5_2("R5.2", "The BC shall leave out of a backup copy the changes of every unfinished unit of work."),
        /// While a unit of work holds the writer role, the BC shall write a backup copy without a wait.
        R5_3("R5.3", "While a unit of work holds the writer role, the BC shall write a backup copy without a wait."),
        /// When the application starts a database at the place of a backup copy, the BC shall start the copy as a database of its own.
        R5_4("R5.4", "When the application starts a database at the place of a backup copy, the BC shall start the copy as a database of its own."),
        /// When the application copies a database without storage, the BC shall write a copy that starts as a database with storage.
        R5_5("R5.5", "When the application copies a database without storage, the BC shall write a copy that starts as a database with storage."),
        /// If something exists at the place for a backup copy, then the BC shall reject the request and leave the place as it was.
        R5_6("R5.6", "If something exists at the place for a backup copy, then the BC shall reject the request and leave the place as it was."),
        /// If host storage fails while the BC writes a backup copy, then the BC shall reject the request and remove what it wrote.
        R5_7("R5.7", "If host storage fails while the BC writes a backup copy, then the BC shall reject the request and remove what it wrote."),
        /// If the application starts a database at the place of an incomplete backup copy, then the BC shall reject the start as damaged data.
        R5_8("R5.8", "If the application starts a database at the place of an incomplete backup copy, then the BC shall reject the start as damaged data."),
        /// When the application stops a database, the BC shall undo every unfinished unit of work through `transactions`.
        R6_1("R6.1", "When the application stops a database, the BC shall undo every unfinished unit of work through `transactions`."),
        /// When the application stops a database, the BC shall end every session of that database.
        R6_2("R6.2", "When the application stops a database, the BC shall end every session of that database."),
        /// When the application stops a database that is not running, the BC shall report success without effect.
        R6_3("R6.3", "When the application stops a database that is not running, the BC shall report success without effect."),
        /// If a session sends a statement after the stop of its database, then the BC shall reject it with Derby's error for an ended connection.
        R6_4("R6.4", "If a session sends a statement after the stop of its database, then the BC shall reject it with Derby's error for an ended connection."),
        /// If another application has the database at the stated place running, then the BC shall reject the start with the error that Derby gives.
        R7_1("R7.1", "If another application has the database at the stated place running, then the BC shall reject the start with the error that Derby gives."),
        /// If the stored data is damaged outside an incomplete last write, then the BC shall reject the start with an error that names the damage.
        R7_2("R7.2", "If the stored data is damaged outside an incomplete last write, then the BC shall reject the start with an error that names the damage."),
        /// If a newer version of zdb stored the database, then the BC shall reject the start with an error that names both versions.
        R7_3("R7.3", "If a newer version of zdb stored the database, then the BC shall reject the start with an error that names both versions."),
        /// If the BC cannot read and write at the stated place, then the BC shall reject the request.
        R7_4("R7.4", "If the BC cannot read and write at the stated place, then the BC shall reject the request."),
        /// If the stated place holds something that is not a database, then the BC shall reject the start.
        R7_5("R7.5", "If the stated place holds something that is not a database, then the BC shall reject the start."),
        /// If the name of a database without storage is empty, then the BC shall reject the start.
        R7_6("R7.6", "If the name of a database without storage is empty, then the BC shall reject the start."),
        /// If Derby has an error for the cause of a rejection, then the BC shall reject the request with that error.
        R7_7("R7.7", "If Derby has an error for the cause of a rejection, then the BC shall reject the request with that error."),
        /// If Derby has no error for the cause of a rejection, then the BC shall reject the request with an error that names the cause.
        R7_8("R7.8", "If Derby has no error for the cause of a rejection, then the BC shall reject the request with an error that names the cause."),
        /// If the BC rejects a request, then the BC shall change nothing on host storage.
        R7_9("R7.9", "If the BC rejects a request, then the BC shall change nothing on host storage."),
        /// When the BC has written the changes of a unit of work to host storage, the BC shall emit an event that names the database and the number of bytes written.
        R8_1("R8.1", "When the BC has written the changes of a unit of work to host storage, the BC shall emit an event that names the database and the number of bytes written."),
        /// If host storage fails during a confirmation, then the BC shall give its event the outcome `failed`.
        R8_2("R8.2", "If host storage fails during a confirmation, then the BC shall give its event the outcome `failed`."),
        /// When the BC has started a database with storage, the BC shall emit an event that names the database, the note of the start, and the number of entries and bytes read.
        R8_3("R8.3", "When the BC has started a database with storage, the BC shall emit an event that names the database, the note of the start, and the number of entries and bytes read."),
        /// If the BC rejects the start of a database with storage, then the BC shall give its event the outcome `rejected` and the SQL state of the error.
        R8_4("R8.4", "If the BC rejects the start of a database with storage, then the BC shall give its event the outcome `rejected` and the SQL state of the error."),
        /// The BC shall emit no confirmation or start event for a database without storage, for a unit of work without changes, or for a database that already runs.
        R8_5("R8.5", "The BC shall emit no confirmation or start event for a database without storage, for a unit of work without changes, or for a database that already runs."),
        /// While a database runs, with or without storage, the BC shall emit in each period of a recording an event that names the database, the number of its confirmed tables and the number of confirmed rows it holds in memory.
        R9_1("R9.1", "While a database runs, with or without storage, the BC shall emit in each period of a recording an event that names the database, the number of its confirmed tables and the number of confirmed rows it holds in memory."),
        /// While units of work are open, the BC shall name in that event their number, the age of the oldest one and the number of changes they can still undo.
        R9_2("R9.2", "While units of work are open, the BC shall name in that event their number, the age of the oldest one and the number of changes they can still undo."),
        /// When the application stops a database, the BC shall emit no further usage event for it.
        R9_3("R9.3", "When the application stops a database, the BC shall emit no further usage event for it.");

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
