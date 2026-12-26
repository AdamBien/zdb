# ADR: Use paged transaction storage

**Status:** Accepted

In the context of transactions that change many rows, we have decided to
store rows in copy-on-write pages and keep undo records for individual row
changes, to reduce whole-table copying and retained history, accepting the
extra implementation complexity and page copies. Queries and some constraint
checks still scan rows, and commit still journals whole changed tables.

[Back to reads and changes](incremental-storage.md)

## ADR: Use exact indexes for constraint checks

**Status:** Accepted

In the context of writes that repeatedly scan existing keys and child rows,
we have decided to keep exact constraint indexes beside database row storage,
to make constraint checks proportional to changed keys and matching child
rows, accepting extra retained memory and keeping the indexes private to the
single writer.

## ADR: Share exact constraint indexes with query execution

**Status:** Accepted

In the context of primary and unique lookups, non-unique SQL indexes, and
range predicates, we have decided to evolve `ConstraintIndexes` into the
authoritative logical-index registry.  Its hash maps preserve exact constraint
equality and O(1) duplicate-owner lookup; each index also maintains an ordered
view for SQL range traversal and leftmost-prefix searches.  A row ID is stored
in the affected index entry, never a complete row.  This is one logical index
with two physical access paths: the hash map preserves the existing
`Object.equals` constraint semantics; the ordered map compares according to
SQL `ValueOrder`.  Both currently retain row-ID references, so the ordered
view has a real memory cost.  The per-entry memory cost has not yet been
measured and remains an acceptance item.

The query and mutation selectors use an index only for a supported
equality, range or leftmost-prefix predicate.  Every returned candidate row is
checked by the original WHERE expression before it is changed or returned.
Unsupported expressions and joins continue to use the existing scan path.
Other connections fall back to the committed row scan while the writer is
mutating indexes; the writer may use its own current index state.

### Alternatives considered

| Structure | Equality | Range | Mutation | Snapshot/memory trade-off | Complexity |
|---|---|---|---|---|---|
| SQLite-style B-tree | logarithmic | logarithmic seek plus matching entries | logarithmic | compact pages; page-level copy/write | mature, higher implementation scope |
| H2 MVStore/MVMap-style persistent tree | logarithmic | logarithmic seek plus matching entries | logarithmic path copy | immutable shared nodes fit reader snapshots | moderate/high |
| ART | near-constant for short keys | ordered traversal | key-length dependent | pointer-heavy nodes; good prefix behavior | high |
| Java hash map | expected constant | full scan | expected constant | cheap exact structure; snapshot needs isolation | low |
| Java ordered map (chosen auxiliary path) | logarithmic | logarithmic seek plus matching entries | logarithmic | duplicates row-ID references beside exact constraint map; snapshot overhead not measured | low/moderate |

The ordered map is an incremental Java `TreeMap` auxiliary path, not a paged
B+ tree or persistent tree.  In-place writer changes are undone through the
existing unit-of-work undo stack.  It does not yet provide immutable
incremental index snapshots; non-writer readers avoid observing that mutable
state and scan their committed row snapshot instead.  Persistent ordered
snapshots and measured retained-memory costs remain follow-up work.
