package airhacks.zdb.rows.boundary;

import static airhacks.zdb.rows.Requirement.Rn.*;
import airhacks.zdb.query.control.OpenCursors;
import airhacks.zdb.rows.Requirement;
import airhacks.zdb.rows.control.Outcome;
import airhacks.zdb.rows.control.StatedChanges;
import airhacks.zdb.rows.control.StoredRows;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// The statements of one application session that add, change and remove rows.
/// Each answers with the number of rows it added, changed or removed, and with the notes that Derby gives.
/// `query` reads the conditions, computed values and questions of a statement and holds the cursors of the session.
public class RowStatements {

    StatedChanges stated;

    public RowStatements(Definitions definitions, StoredRows stored) {
        this.stated = new StatedChanges(definitions, stored);
    }

    /// The open cursors of the session are handed in when the session changes or removes the row a cursor is on.
    public RowStatements(Definitions definitions, StoredRows stored, OpenCursors cursors) {
        this.stated = new StatedChanges(definitions, stored, cursors);
    }

    @Requirement({ R1_1, R1_2, R1_3, R1_4, R1_5, R1_6, R1_7 })
    public Outcome addRows(UnitOfWork unit, String statement) {
        return this.stated.addRows(unit, statement);
    }

    @Requirement({ R3_1, R3_2, R3_3, R3_4, R3_5, R3_6, R7_2 })
    public Outcome changeRows(UnitOfWork unit, String statement) {
        return this.stated.changeRows(unit, statement);
    }

    @Requirement({ R4_1, R4_2, R4_3, R4_4, R4_5, R7_2 })
    public Outcome removeRows(UnitOfWork unit, String statement) {
        return this.stated.removeRows(unit, statement);
    }

    @Requirement({ R5_1, R5_2, R5_3 })
    public Outcome emptyTable(UnitOfWork unit, String statement) {
        return this.stated.emptyTable(unit, statement);
    }

    @Requirement({ R6_1, R6_3, R6_4 })
    public Outcome changeCurrentRow(UnitOfWork unit, String statement) {
        return this.stated.changeCurrentRow(unit, statement);
    }

    @Requirement({ R6_2, R6_3, R6_4 })
    public Outcome removeCurrentRow(UnitOfWork unit, String statement) {
        return this.stated.removeCurrentRow(unit, statement);
    }
}
