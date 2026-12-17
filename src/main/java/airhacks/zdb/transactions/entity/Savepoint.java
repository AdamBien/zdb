package airhacks.zdb.transactions.entity;

/// A named point inside a unit of work. The position counts the changes made before it.
public record Savepoint(String name, int position) {
}
