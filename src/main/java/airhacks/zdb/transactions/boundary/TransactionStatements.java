package airhacks.zdb.transactions.boundary;

import static airhacks.zdb.transactions.Requirement.Rn.*;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.transactions.Requirement;
import airhacks.zdb.transactions.control.Session;
import airhacks.zdb.transactions.control.StatedWork;

/// The statements of one application session that start, structure and end its units of work.
public class TransactionStatements {

    StatedWork stated;

    public TransactionStatements(Session session, Definitions definitions) {
        this.stated = new StatedWork(session, definitions);
    }

    @Requirement({ R2_3, R2_4, R2_5 })
    public void chooseConfirmation(String statement) {
        this.stated.chooseConfirmation(statement);
    }

    @Requirement({ R5_1, R5_8 })
    public void setSavepoint(String statement) {
        this.stated.setSavepoint(statement);
    }

    @Requirement({ R5_2, R5_3, R5_4, R5_7 })
    public void undoToSavepoint(String statement) {
        this.stated.undoToSavepoint(statement);
    }

    @Requirement({ R5_5, R5_7 })
    public void releaseSavepoint(String statement) {
        this.stated.releaseSavepoint(statement);
    }

    @Requirement({ R8_1, R8_2, R8_4 })
    public void lockTable(String statement) {
        this.stated.lockTable(statement);
    }

    @Requirement({ R3_1, R3_3, R3_6, R3_7, R5_6 })
    public void confirmWork(String statement) {
        this.stated.confirmWork(statement);
    }

    @Requirement({ R4_1, R4_2, R4_3, R5_6 })
    public void undoWork(String statement) {
        this.stated.undoWork(statement);
    }

    @Requirement({ R9_1, R9_2 })
    public void chooseIsolation(String statement) {
        this.stated.chooseIsolation(statement);
    }
}
