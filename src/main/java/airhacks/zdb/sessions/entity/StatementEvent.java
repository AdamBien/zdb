package airhacks.zdb.sessions.entity;

import static airhacks.zdb.Concern.Kind.OBSERVABILITY;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import airhacks.zdb.Concern;
import jdk.jfr.Category;
import jdk.jfr.Description;
import jdk.jfr.Event;
import jdk.jfr.Label;
import jdk.jfr.Name;

@Concern(OBSERVABILITY)
@Name(StatementEvent.NAME)
@Label("Statement")
@Category({ "zdb", "sessions" })
@Description("One statement that a session ran, or the opening of a named cursor")
public class StatementEvent extends Event {

    public static final String NAME = "airhacks.zdb.sessions.Statement";

    /// The words that start a statement of the SQL subset. A closed set, so no word of a wrong statement reaches a recording.
    enum Kind {
        SELECT, VALUES, INSERT, UPDATE, DELETE, TRUNCATE, CREATE, ALTER, RENAME, DROP, DECLARE, SET, COMMIT, ROLLBACK, SAVEPOINT,
        RELEASE, LOCK, OTHER;

        static final Pattern FIRST_WORD = Pattern.compile("[\\s(]*([A-Za-z]+)");

        /// Answers a missing statement too: an event never replaces the error of the statement it describes.
        static Kind of(String statement) {
            if (statement == null) {
                return OTHER;
            }
            var start = FIRST_WORD.matcher(statement);
            if (!start.lookingAt()) {
                return OTHER;
            }
            var word = start.group(1).toUpperCase(Locale.ROOT);
            return Stream.of(values()).filter(kind -> kind.name().equals(word)).findFirst().orElse(OTHER);
        }
    }

    @Label("Database")
    @Description("The place of the database, or its name when it has no storage")
    public String database;

    @Label("Kind")
    @Description("The word that starts the statement, OTHER when no statement starts with it")
    public String kind;

    @Label("Rows")
    @Description("The rows of the answer, or the rows added, changed or removed; 0 for any other statement and for a cursor")
    public long rows;

    @Label("Outcome")
    @Description("success, rejected with an SQL state, or failed when zdb itself failed")
    public String outcome = "failed";

    @Label("SQL State")
    @Description("The SQL state of a rejected statement, blank otherwise")
    public String sqlState = "";

    public void succeeded(long rows) {
        this.outcome = "success";
        this.rows = rows;
    }

    public void rejected(String sqlState) {
        this.outcome = "rejected";
        this.sqlState = sqlState;
    }

    public void describe(String database, String statement) {
        this.database = database;
        this.kind = Kind.of(statement).name();
    }
}
