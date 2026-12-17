package airhacks.zdb.recovery.boundary;

import static airhacks.zdb.recovery.Requirement.Rn.*;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import airhacks.zdb.recovery.Requirement;
import airhacks.zdb.recovery.control.Places;
import airhacks.zdb.recovery.control.RunningDatabase;
import airhacks.zdb.recovery.control.Started;
import airhacks.zdb.recovery.control.Started.Note;
import airhacks.zdb.recovery.entity.Database;
import airhacks.zdb.schema.control.Rejection.Reason;

/// The databases of one application. The application keeps one instance for as long as it runs.
public class Databases {

    Map<String, RunningDatabase> running = new HashMap<>();

    /// Starts the database at a place on host storage; a place that holds none gets a new, empty database.
    @Requirement({ R1_1, R1_2, R1_3, R1_4, R1_5, R1_6, R1_7, R1_8, R1_9 })
    public synchronized Started startDatabase(Path place) {
        return start(Database.at(place));
    }

    /// Starts a database without storage under a name; it is gone when it stops.
    @Requirement({ R4_1, R4_2, R4_3, R4_4, R7_6 })
    public synchronized Started startDatabase(String name) {
        if (name == null || name.isBlank()) {
            throw Reason.NAME_MISSING.of();
        }
        return start(Database.named(name));
    }

    Started start(Database database) {
        var already = this.running.get(database.identity());
        if (already != null) {
            return new Started(already, Note.ALREADY_RUNNING);
        }
        var started = database.hasStorage() ? Places.start(database)
                : new Started(RunningDatabase.withoutStorage(database), Note.NEW);
        this.running.put(database.identity(), started.running());
        return started;
    }

    @Requirement({ R5_1, R5_2, R5_3, R5_5, R5_6, R5_7 })
    public void copyDatabase(RunningDatabase database, Path place) {
        if (!database.database().isRunning()) {
            throw Reason.DATABASE_NOT_RUNNING.of(database.database());
        }
        Places.copy(database, place.toAbsolutePath().normalize());
    }

    @Requirement({ R6_1, R6_2, R6_3, R6_4 })
    public synchronized void stopDatabase(RunningDatabase database) {
        if (!database.database().isRunning()) {
            return;
        }
        this.running.remove(database.database().identity());
        Places.stop(database);
    }
}
