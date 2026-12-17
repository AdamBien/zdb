import static airhacks.zdb.recovery.Requirement.Rn.*;
import airhacks.zdb.recovery.Requirement.Rn;

record Pending(Rn req, String blockedBy) {
}

/// Statements of the recovery spec that no test can exercise yet. The file fails until each has a real test.
void main() {
    var pending = List.of(
        new Pending(R1_9, "needs a database that an older version of zdb stored: this is the first version"),
        new Pending(R5_7, "needs host storage that fails in the middle of a backup copy: a test cannot make it fail from outside"));
    var report = pending.stream()
            .map(p -> "%s — %s — %s".formatted(p.req(), p.req().statement(), p.blockedBy()))
            .collect(Collectors.joining("\n"));
    throw new AssertionError("untested statements:\n" + report);
}
