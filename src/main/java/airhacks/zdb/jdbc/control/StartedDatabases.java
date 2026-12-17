package airhacks.zdb.jdbc.control;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import airhacks.zdb.recovery.boundary.Databases;
import airhacks.zdb.recovery.control.Places;
import airhacks.zdb.recovery.control.RunningDatabase;
import airhacks.zdb.recovery.control.RunningDatabases;
import airhacks.zdb.recovery.control.Started;
import airhacks.zdb.recovery.entity.Database;

/// Finds the running database that an address names, or starts it.
/// A database that a connection started stops when the application ends; any other database is left alone.
public interface StartedDatabases {

    Set<RunningDatabase> STARTED = ConcurrentHashMap.newKeySet();
    Thread AT_END = atEnd();

    /// The database of a connection, and whether it existed before the connection asked for it.
    record Found(RunningDatabase running, boolean existed) {
    }

    static Thread atEnd() {
        var stop = new Thread(StartedDatabases::stopAll, "zdb-stop");
        Runtime.getRuntime().addShutdownHook(stop);
        return stop;
    }

    static void stopAll() {
        var databases = new Databases();
        STARTED.stream().filter(running -> running.database().isRunning()).forEach(databases::stopDatabase);
        STARTED.clear();
    }

    static Found find(Address address) throws SQLException {
        var database = named(address);
        synchronized (STARTED) {
            var running = RunningDatabases.find(database);
            if (running.isPresent()) {
                return new Found(running.get(), true);
            }
            var existed = database.place().map(Places::holdsDatabase).orElse(false);
            if (!existed && !address.create()) {
                throw Failure.DATABASE_NOT_FOUND.of(address.database());
            }
            var started = start(database, address);
            STARTED.add(started.running());
            return new Found(started.running(), existed);
        }
    }

    static Database named(Address address) throws SQLException {
        var missing = address.create() ? Failure.DATABASE_NOT_CREATED : Failure.DATABASE_NOT_FOUND;
        if (!address.namesDatabase()) {
            throw missing.of(address.database());
        }
        try {
            return address.withoutStorage() ? Database.named(address.database()) : Database.at(Path.of(address.database()));
        } catch (InvalidPathException _) {
            throw missing.of(address.database());
        }
    }

    static Started start(Database database, Address address) {
        var databases = new Databases();
        return database.place().map(databases::startDatabase).orElseGet(() -> databases.startDatabase(address.database()));
    }
}
