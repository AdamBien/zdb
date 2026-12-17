import static airhacks.zdb.sessions.Requirement.Rn.*;
import airhacks.zdb.sessions.Requirement.Rn;

record Pending(Rn req, String blockedBy) {
}

/// Statements of the sessions spec that no test can exercise yet. The file fails until each has a real test.
void main() {
    var pending = List.of(
        new Pending(R8_3, "a closed session answers nothing, and no statement can add or read a row of a temporary table yet (rows R9.1, R9.2)"));
    var report = pending.stream()
            .map(p -> "%s — %s — %s".formatted(p.req(), p.req().statement(), p.blockedBy()))
            .collect(Collectors.joining("\n"));
    throw new AssertionError("untested statements:\n" + report);
}
