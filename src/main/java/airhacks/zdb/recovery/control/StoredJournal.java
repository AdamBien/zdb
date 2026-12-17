package airhacks.zdb.recovery.control;

import static airhacks.zdb.recovery.Requirement.Rn.*;
import java.io.IOException;
import airhacks.zdb.recovery.Requirement;
import airhacks.zdb.rows.control.StoredRows;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.schema.control.Rejection.Reason;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// Keeps the changes of each unit of work in the journal file of a database before the unit of work is confirmed.
public class StoredJournal implements Journal {

    JournalFile file;
    Definitions definitions;
    StoredRows storedRows;

    StoredJournal(JournalFile file, Definitions definitions, StoredRows storedRows) {
        this.file = file;
        this.definitions = definitions;
        this.storedRows = storedRows;
    }

    @Requirement({ R3_1, R3_2, R3_3, R3_4, R3_5 })
    @Override
    public void keep(UnitOfWork unit) {
        var change = Change.of(unit, this.definitions, this.storedRows);
        if (change.isEmpty()) {
            return;
        }
        try {
            this.file.append(new JournalFile.Entry(JournalFile.CHANGE, change.encoded()));
        } catch (IOException _) {
            throw Reason.STORAGE_FAILED.of();
        }
    }
}
