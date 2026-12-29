package airhacks.zdb.recovery.entity;

import static airhacks.zdb.Concern.Kind.OBSERVABILITY;
import airhacks.zdb.Concern;
import jdk.jfr.Category;
import jdk.jfr.Description;
import jdk.jfr.Event;
import jdk.jfr.Label;
import jdk.jfr.Name;

@Concern(OBSERVABILITY)
@Name(StartEvent.NAME)
@Label("Start")
@Category({ "zdb", "recovery" })
@Description("The start of a database with storage, with the restore of its last confirmed state")
public class StartEvent extends Event {

    public static final String NAME = "airhacks.zdb.recovery.Start";

    @Label("Database")
    @Description("The place of the database")
    public String database;

    @Label("Note")
    @Description("How the database came up: new, stopped in order, or recovered after a crash; blank when the start did not succeed")
    public String note = "";

    @Label("Entries")
    @Description("The entries read from the journal file")
    public int entries;

    @Label("Bytes")
    @Description("The length of the journal file that was read")
    public long bytes;

    @Label("Outcome")
    @Description("success, rejected with an SQL state, or failed when zdb itself failed")
    public String outcome = "failed";

    @Label("SQL State")
    @Description("The SQL state of a rejected start, blank otherwise")
    public String sqlState = "";

    public void read(int entries, long bytes) {
        this.entries = entries;
        this.bytes = bytes;
    }

    public void succeeded(String note) {
        this.outcome = "success";
        this.note = note;
    }

    public void rejected(String sqlState) {
        this.outcome = "rejected";
        this.sqlState = sqlState;
    }
}
