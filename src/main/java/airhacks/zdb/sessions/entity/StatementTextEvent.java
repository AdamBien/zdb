package airhacks.zdb.sessions.entity;

import static airhacks.zdb.Concern.Kind.OBSERVABILITY;
import airhacks.zdb.Concern;
import jdk.jfr.Category;
import jdk.jfr.Description;
import jdk.jfr.Enabled;
import jdk.jfr.Event;
import jdk.jfr.Label;
import jdk.jfr.Name;

/// Off by default and an event of its own, because a recording switches whole events on and not single fields.
@Concern(OBSERVABILITY)
@Name(StatementTextEvent.NAME)
@Label("Statement Text")
@Category({ "zdb", "sessions" })
@Description("The text of one statement, with every value written into it. Off by default: whoever records it records data")
@Enabled(false)
public class StatementTextEvent extends Event {

    public static final String NAME = "airhacks.zdb.sessions.StatementText";

    @Label("Database")
    @Description("The place of the database, or its name when it has no storage")
    public String database;

    @Label("Kind")
    @Description("The word that starts the statement, OTHER when no statement starts with it")
    public String kind;

    @Label("Outcome")
    @Description("success, rejected with an SQL state, or failed when zdb itself failed")
    public String outcome;

    @Label("SQL State")
    @Description("The SQL state of a rejected statement, blank otherwise")
    public String sqlState;

    @Label("SQL")
    @Description("The statement as the application sent it: literals are included, the values for ? marks are not")
    public String sql;

    public void describe(StatementEvent statement, String sql) {
        this.database = statement.database;
        this.kind = statement.kind;
        this.outcome = statement.outcome;
        this.sqlState = statement.sqlState;
        this.sql = sql;
    }
}
