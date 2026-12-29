package airhacks.zdb.recovery.entity;

import static airhacks.zdb.Concern.Kind.OBSERVABILITY;
import airhacks.zdb.Concern;
import jdk.jfr.Category;
import jdk.jfr.Description;
import jdk.jfr.Event;
import jdk.jfr.Label;
import jdk.jfr.Name;

@Concern(OBSERVABILITY)
@Name(ConfirmationEvent.NAME)
@Label("Confirmation")
@Category({ "zdb", "recovery" })
@Description("The changes of one unit of work, encoded and written to host storage")
public class ConfirmationEvent extends Event {

    public static final String NAME = "airhacks.zdb.recovery.Confirmation";

    @Label("Database")
    @Description("The place of the database")
    public String database;

    @Label("Bytes")
    @Description("The bytes written: every row of each changed table, 0 when the write failed")
    public long bytes;

    @Label("Outcome")
    @Description("success or failed")
    public String outcome = "failed";

    public void succeeded(long bytes) {
        this.outcome = "success";
        this.bytes = bytes;
    }
}
