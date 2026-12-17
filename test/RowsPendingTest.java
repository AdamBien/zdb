import static airhacks.zdb.rows.Requirement.Rn.*;
import airhacks.zdb.rows.Requirement.Rn;

record Pending(Rn req, String blockedBy) {
}

/// Statements of the rows spec that no test can exercise yet. The file fails until each has a real test.
void main() {
    var pending = List.of(
        new Pending(R8_3, "needs rows that outlive the application: the `recovery` capability does not exist yet"),
        new Pending(R9_1, "the temporary tables of a session live in the boundary of `schema`, which `rows` cannot reach"),
        new Pending(R9_2, "the temporary tables of a session live in the boundary of `schema`, which `rows` cannot reach"));
    var report = pending.stream()
            .map(p -> "%s — %s — %s".formatted(p.req(), p.req().statement(), p.blockedBy()))
            .collect(Collectors.joining("\n"));
    throw new AssertionError("untested statements:\n" + report);
}
