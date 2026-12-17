import static airhacks.zdb.transactions.Requirement.Rn.*;
import airhacks.zdb.transactions.Requirement.Rn;

record Pending(Rn req, String blockedBy) {
}

/// Statements of the transactions spec that no test can exercise yet. The file fails until each has a real test.
void main() {
    var pending = List.of(
        new Pending(R3_2, "needs a component that takes confirmed changes: the `recovery` capability does not exist yet"),
        new Pending(R3_4, "needs durable storage that can fail: the `recovery` capability does not exist yet"),
        new Pending(R3_5, "needs the response of `recovery`: the `recovery` capability does not exist yet"),
        new Pending(R8_3, "needs a question that marks its rows: the `query` capability does not exist yet"),
        new Pending(R8_4, "needs to know which tables exist: the system doc forbids a call from `transactions` to `schema`"));
    var report = pending.stream()
            .map(p -> "%s — %s — %s".formatted(p.req(), p.req().statement(), p.blockedBy()))
            .collect(Collectors.joining("\n"));
    throw new AssertionError("untested statements:\n" + report);
}
