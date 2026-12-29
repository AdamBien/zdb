package airhacks.zdb.recovery.control;

import static airhacks.zdb.recovery.Requirement.Rn.*;
import java.io.IOException;
import airhacks.zdb.recovery.Requirement;
import airhacks.zdb.recovery.entity.ConfirmationEvent;
import airhacks.zdb.recovery.entity.Database;
import airhacks.zdb.rows.control.StoredRows;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.schema.control.Rejection.Reason;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// Keeps the changes of each unit of work in the journal file of a database before the unit of work is confirmed.
public class StoredJournal implements Journal {

    Database database;
    JournalFile file;
    Definitions definitions;
    StoredRows storedRows;

    StoredJournal(Database database, JournalFile file, Definitions definitions, StoredRows storedRows) {
        this.database = database;
        this.file = file;
        this.definitions = definitions;
        this.storedRows = storedRows;
    }

    @Requirement({ R3_1, R3_2, R3_3, R3_4, R3_5, R8_1, R8_2, R8_5 })
    @Override
    public void keep(UnitOfWork unit) {
        var event = new ConfirmationEvent();
        event.begin();
        var change = Change.of(unit, this.definitions, this.storedRows);
        if (change.isEmpty()) {
            return;
        }
        try {
            event.succeeded(this.file.append(new JournalFile.Entry(JournalFile.CHANGE, change.encoded())));
        } catch (IOException _) {
            throw Reason.STORAGE_FAILED.of();
        } finally {
            event.end();
            if (event.shouldCommit()) {
                event.database = this.database.toString();
                event.commit();
            }
        }
    }
}
