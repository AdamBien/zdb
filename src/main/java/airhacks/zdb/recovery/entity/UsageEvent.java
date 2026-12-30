package airhacks.zdb.recovery.entity;

import static airhacks.zdb.Concern.Kind.OBSERVABILITY;
import java.time.Duration;
import airhacks.zdb.Concern;
import jdk.jfr.Category;
import jdk.jfr.Description;
import jdk.jfr.Event;
import jdk.jfr.Label;
import jdk.jfr.Name;
import jdk.jfr.Period;
import jdk.jfr.StackTrace;
import jdk.jfr.Timespan;

/// Counts and no bytes: the platform records the heap itself, this event tells which database fills it and why.
@Concern(OBSERVABILITY)
@Name(UsageEvent.NAME)
@Label("Usage")
@Category({ "zdb", "recovery" })
@Description("What one running database holds in memory, reported periodically")
@Period("10 s")
@StackTrace(false)
public class UsageEvent extends Event {

    public static final String NAME = "airhacks.zdb.recovery.Usage";

    @Label("Database")
    @Description("The place of the database, or its name when it has no storage")
    public String database;

    @Label("Tables")
    @Description("The confirmed tables of the application, without the built-in ones")
    public long tables;

    @Label("Rows")
    @Description("The confirmed rows held in memory, whether or not their table still exists")
    public long rows;

    @Label("Open Units")
    @Description("The units of work that are neither confirmed nor undone")
    public int openUnits;

    @Label("Oldest Unit Age")
    @Description("The time since the start of the oldest open unit of work, 0 when none is open")
    @Timespan(Timespan.NANOSECONDS)
    public long oldestUnitAge;

    @Label("Undo Steps")
    @Description("The changes that open units of work can still undo; each keeps an earlier state in memory")
    public long undoSteps;

    public void holds(long tables, long rows) {
        this.tables = tables;
        this.rows = rows;
    }

    public void unfinished(int openUnits, Duration oldestUnitAge, long undoSteps) {
        this.openUnits = openUnits;
        this.oldestUnitAge = oldestUnitAge.toNanos();
        this.undoSteps = undoSteps;
    }
}
