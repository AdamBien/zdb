import static airhacks.zdb.schema.Requirement.Rn.*;
import airhacks.zdb.schema.Requirement.Rn;

record Pending(Rn req, String blockedBy) {
}

/// Statements of the schema spec that no test can exercise yet. The file fails until each has a real test.
void main() {
    var pending = List.of(
        new Pending(R12_1, "the definition-as-statement feature is not built (spec decision D3)"));
    var report = pending.stream()
            .map(p -> "%s — %s — %s".formatted(p.req(), p.req().statement(), p.blockedBy()))
            .collect(Collectors.joining("\n"));
    throw new AssertionError("untested statements:\n" + report);
}
