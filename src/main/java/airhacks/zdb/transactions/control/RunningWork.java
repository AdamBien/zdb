package airhacks.zdb.transactions.control;

import static airhacks.zdb.transactions.Requirement.Rn.*;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import airhacks.zcfg.ZCfg;
import airhacks.zdb.transactions.Requirement;
import airhacks.zdb.transactions.control.Rejection.Reason;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// The open units of work of one database and the writer role that one of them holds at a time.
public class RunningWork {

    public static final Duration DEFAULT_WAIT_LIMIT = Duration.ofSeconds(60);
    public static final String WAIT_LIMIT_KEY = "zdb.wait.limit";
    static final String APPLICATION = "zdb";

    Duration waitLimit;
    UnitOfWork writer;
    Set<UnitOfWork> open = new LinkedHashSet<>();
    long started;

    public RunningWork() {
        this(DEFAULT_WAIT_LIMIT);
    }

    public RunningWork(Duration waitLimit) {
        this.waitLimit = waitLimit;
    }

    /// The wait limit comes from the application's configuration, in whole seconds under `zdb.wait.limit`.
    @Requirement({ R6_6, R6_7, R6_8, R6_9 })
    public static RunningWork configured() {
        ZCfg.load(APPLICATION);
        return new RunningWork(waitLimit(ZCfg.string(WAIT_LIMIT_KEY)));
    }

    static Duration waitLimit(String configured) {
        if (configured == null) {
            return DEFAULT_WAIT_LIMIT;
        }
        if (!configured.strip().matches("0*[1-9][0-9]{0,8}")) {
            throw Reason.INVALID_PROPERTY_VALUE.of(WAIT_LIMIT_KEY, configured);
        }
        return Duration.ofSeconds(Long.parseLong(configured.strip()));
    }

    public Duration waitLimit() {
        return this.waitLimit;
    }

    public synchronized UnitOfWork start() {
        var unit = new UnitOfWork(++this.started, this::reserveWriterRole);
        this.open.add(unit);
        unit.onEnd(() -> ended(unit));
        return unit;
    }

    @Requirement({ R6_1, R6_2, R6_4 })
    synchronized void reserveWriterRole(UnitOfWork unit) {
        var deadline = System.nanoTime() + this.waitLimit.toNanos();
        while (this.writer != null && this.writer != unit) {
            var remaining = Duration.ofNanos(deadline - System.nanoTime());
            if (!remaining.isPositive()) {
                throw Reason.LOCK_TIMEOUT.of();
            }
            waitUpTo(remaining);
        }
        this.writer = unit;
    }

    void waitUpTo(Duration remaining) {
        try {
            wait(remaining.toMillis() + 1);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            throw Reason.LOCK_TIMEOUT.of();
        }
    }

    @Requirement(R6_3)
    synchronized void ended(UnitOfWork unit) {
        this.open.remove(unit);
        if (this.writer == unit) {
            this.writer = null;
            notifyAll();
        }
    }

    public synchronized Optional<UnitOfWork> writer() {
        return Optional.ofNullable(this.writer);
    }

    public synchronized List<UnitOfWork> open() {
        return List.copyOf(this.open);
    }
}
