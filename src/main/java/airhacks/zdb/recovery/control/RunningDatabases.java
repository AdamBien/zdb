package airhacks.zdb.recovery.control;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import airhacks.zdb.recovery.entity.Database;

/// The databases that run in this application, whoever started them.
/// A connection address finds the running database it names here.
public interface RunningDatabases {

    Map<String, RunningDatabase> RUNNING = new ConcurrentHashMap<>();

    static RunningDatabase started(RunningDatabase running) {
        RUNNING.put(running.database().identity(), running);
        Usage.report();
        return running;
    }

    static void stopped(RunningDatabase running) {
        RUNNING.remove(running.database().identity(), running);
    }

    static Optional<RunningDatabase> find(Database database) {
        return Optional.ofNullable(RUNNING.get(database.identity()));
    }
}
