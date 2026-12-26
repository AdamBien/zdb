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
in the affected index entry, never a complete row.  The view is used only for
ordered/range access and is not a second constraint-authority structure.

The query and mutation selectors use an index only for a supported
equality, range or leftmost-prefix predicate.  Every returned candidate row is
checked by the original WHERE expression before it is changed or returned.
Unsupported expressions and joins continue to use the existing scan path.
