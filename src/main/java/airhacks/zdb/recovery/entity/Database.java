package airhacks.zdb.recovery.entity;

import java.nio.file.Path;
import java.util.Optional;

/// The data of one application: kept at a place on host storage, or without storage under a name.
/// It runs from its start until its stop.
public class Database {

    static final String NAME_PREFIX = "name:";

    String name;
    Path place;
    boolean running = true;

    Database(String name, Path place) {
        this.name = name;
        this.place = place;
    }

    public static Database at(Path place) {
        return new Database(null, place.toAbsolutePath().normalize());
    }

    public static Database named(String name) {
        return new Database(name, null);
    }

    public boolean hasStorage() {
        return this.place != null;
    }

    public Optional<Path> place() {
        return Optional.ofNullable(this.place);
    }

    /// What tells one database of an application from another: its place, or its name when it has no storage.
    public String identity() {
        return hasStorage() ? this.place.toString() : NAME_PREFIX + this.name;
    }

    public boolean isRunning() {
        return this.running;
    }

    public void stopped() {
        this.running = false;
    }

    @Override
    public String toString() {
        return hasStorage() ? this.place.toString() : this.name;
    }
}
