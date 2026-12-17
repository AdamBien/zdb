package airhacks.zdb.query.boundary;

import static airhacks.zdb.query.Requirement.Rn.*;
import java.util.List;
import java.util.Optional;
import airhacks.zdb.query.Requirement;
import airhacks.zdb.query.control.Answer;
import airhacks.zdb.query.control.Answering;
import airhacks.zdb.query.control.OpenCursors;
import airhacks.zdb.query.entity.Cursor;
import airhacks.zdb.rows.control.StoredRows;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.schema.control.Rejection.Reason;
import airhacks.zdb.transactions.control.Session;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// The questions and cursors of one application session.
/// A cursor needs a unit of work that stays open, so it lives only while the session does not confirm every statement.
public class QueryStatements {

    Session session;
    Definitions definitions;
    StoredRows storedRows;
    OpenCursors cursors;

    public QueryStatements(Session session, Definitions definitions, StoredRows storedRows) {
        this(session, definitions, storedRows, new OpenCursors());
    }

    /// The open cursors are handed in when the session also changes or removes the row a cursor is on.
    public QueryStatements(Session session, Definitions definitions, StoredRows storedRows, OpenCursors cursors) {
        this.session = session;
        this.definitions = definitions;
        this.storedRows = storedRows;
        this.cursors = cursors;
    }

    @Requirement({ R1_1, R1_2, R1_3, R1_4, R1_5, R1_6, R1_7, R1_8, R2_1, R2_2, R2_3, R2_4, R2_5, R2_6, R2_7, R2_8, R2_9, R2_10,
            R2_11, R2_12, R2_13, R3_1, R3_2, R4_1, R4_2, R4_3, R4_4, R4_5, R4_6, R5_1, R5_2, R5_3, R5_4, R7_1, R7_2, R7_3, R7_4 })
    public Answer askQuestion(String statement, Object... parameters) {
        return this.session.ask(unit -> Answering.of(this.definitions, this.storedRows, unit, parameters).answer(statement));
    }

    @Requirement({ R6_1, R6_2, R6_6, R6_7, R6_8, R6_10, R6_11 })
    public void openCursor(String name, String statement, Object... parameters) {
        this.session.run(unit -> open(unit, name.toUpperCase(), statement, parameters));
    }

    void open(UnitOfWork unit, String name, String statement, Object... parameters) {
        this.cursors.requireFree(name);
        var answering = Answering.of(this.definitions, this.storedRows, unit, parameters);
        var answer = answering.answer(statement);
        var marked = answering.marked()
                .orElseThrow(() -> Reason.NOT_IMPLEMENTED.of("a cursor for a question that does not mark its rows"));
        this.cursors.open(unit, new Cursor(name, marked.schema(), marked.table(), marked.rows(), answer.rows()));
    }

    /// Gives the next row of the cursor; empty when there are no more rows.
    @Requirement({ R6_3, R6_4, R6_9 })
    public Optional<List<Object>> stepCursor(String name) {
        return this.cursors.open(name.toUpperCase()).step();
    }

    @Requirement({ R6_5, R6_9 })
    public void closeCursor(String name) {
        this.cursors.close(name.toUpperCase());
    }
}
