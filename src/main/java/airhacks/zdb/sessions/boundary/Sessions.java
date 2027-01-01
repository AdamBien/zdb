package airhacks.zdb.sessions.boundary;

import static airhacks.zdb.sessions.Requirement.Rn.*;
import java.util.List;
import java.util.Optional;
import airhacks.zdb.recovery.control.RunningDatabase;
import airhacks.zdb.sessions.Requirement;
import airhacks.zdb.sessions.control.Answer;
import airhacks.zdb.sessions.control.OpenSession;

/// The way of the application to a running database: open a session, send statements to it, close it.
/// A rejected request ends in the one rejection of a session, with Derby's SQL state and text.
public interface Sessions {

    @Requirement({ R1_1, R1_2, R1_3, R1_4, R1_5, R1_6, R1_7 })
    static OpenSession openSession(RunningDatabase database) {
        return OpenSession.on(database);
    }

    @Requirement({ R2_1, R2_2, R2_3 })
    static void chooseConfirmation(OpenSession session, boolean on) {
        session.chooseConfirmation(on);
    }

    /// Runs one statement of the SQL subset with a value for each `?` mark, in the order of the marks.
    @Requirement({ R3_1, R3_2, R3_3, R3_4, R3_5, R3_6, R3_7, R3_8, R3_9, R3_10, R3_11, R4_1, R4_2, R4_3, R4_4, R4_5, R4_6, R4_7, R5_1,
            R5_2, R6_1, R6_2, R6_3, R6_4, R6_5, R6_6, R6_7 })
    static Answer runStatement(OpenSession session, String statement, Object... values) {
        return session.run(statement, values);
    }

    @Requirement({ R7_1, R7_5 })
    static void openCursor(OpenSession session, String name, String question, Object... values) {
        session.openCursor(name, question, values);
    }

    /// The next row of the cursor; empty when the cursor has no more rows.
    @Requirement({ R7_2, R7_3, R7_5 })
    static Optional<List<Object>> stepCursor(OpenSession session, String name) {
        return session.stepCursor(name);
    }

    @Requirement({ R7_4, R7_5 })
    static void closeCursor(OpenSession session, String name) {
        session.closeCursor(name);
    }

    @Requirement({ R8_1, R8_2, R8_3, R8_4, R8_5, R8_6, R8_7, R8_8 })
    static void closeSession(OpenSession session) {
        session.close();
    }
}
