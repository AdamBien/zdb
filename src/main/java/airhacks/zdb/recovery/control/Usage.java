package airhacks.zdb.recovery.control;

import static airhacks.zdb.Concern.Kind.OBSERVABILITY;
import static airhacks.zdb.recovery.Requirement.Rn.*;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import airhacks.zdb.Concern;
import airhacks.zdb.recovery.Requirement;
import airhacks.zdb.recovery.entity.UsageEvent;
import airhacks.zdb.transactions.entity.UnitOfWork;
import jdk.jfr.FlightRecorder;

/// Reports what every running database holds, each time a recording asks for it.
@Concern(OBSERVABILITY)
public interface Usage {

    AtomicBoolean REPORTED = new AtomicBoolean();

    /// One hook serves all databases: a hook for each would keep a stopped database in memory.
    static void report() {
        if (REPORTED.compareAndSet(false, true)) {
            FlightRecorder.addPeriodicEvent(UsageEvent.class, Usage::emit);
        }
    }

    @Requirement(R9_3)
    static void emit() {
        RunningDatabases.RUNNING.values().forEach(Usage::emit);
    }

    /// Runs on a thread of the recorder, so it reads only what a session never changes in place.
    @Requirement({ R9_1, R9_2 })
    static void emit(RunningDatabase running) {
        var event = new UsageEvent();
        var open = running.work().open();
        event.database = running.database().toString();
        event.holds(running.definitions().confirmedTables(), running.storedRows().confirmedRows());
        event.unfinished(open.size(), oldestAge(open), open.stream().mapToLong(UnitOfWork::position).sum());
        event.commit();
    }

    static Duration oldestAge(List<UnitOfWork> open) {
        return open.stream().map(UnitOfWork::age).max(Comparator.naturalOrder()).orElse(Duration.ZERO);
    }
}
