import static airhacks.zdb.rows.Requirement.Rn.*;
import airhacks.zdb.rows.Requirement.Rn;

record Pending(Rn req, String blockedBy) {
}

/// Statements of the rows spec that no test can exercise yet. The file fails until each has a real test.
void main() {
    var query = "the `query` capability does not exist yet";
    var pending = List.of(
        new Pending(R1_5, "needs the answer of a question: " + query),
        new Pending(R2_5, "a check is a condition: " + query),
        new Pending(R3_1, "needs the rows a condition names: " + query),
        new Pending(R3_3, "needs a computed value: " + query),
        new Pending(R4_1, "needs the rows a condition names: " + query),
        new Pending(R6_1, "needs a cursor: " + query),
        new Pending(R6_2, "needs a cursor: " + query),
        new Pending(R6_3, "needs a cursor: " + query),
        new Pending(R6_4, "needs a cursor: " + query),
        new Pending(R7_2, "needs a condition that no row matches: " + query),
        new Pending(R8_3, "needs rows that outlive the application: the `recovery` capability does not exist yet"),
        new Pending(R9_1, "the temporary tables of a session live in the boundary of `schema`, which `rows` cannot reach"),
        new Pending(R9_2, "the temporary tables of a session live in the boundary of `schema`, which `rows` cannot reach"));
    var report = pending.stream()
            .map(p -> "%s — %s — %s".formatted(p.req(), p.req().statement(), p.blockedBy()))
            .collect(Collectors.joining("\n"));
    throw new AssertionError("untested statements:\n" + report);
}
