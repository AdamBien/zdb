# Incremental transaction storage

## Layout and ownership

Each table has a persistent radix directory of 256-slot on-heap pages. A page
holds `Row` references; null slots are deleted rows. The committed directory
and pages are immutable after publication. A writer's editor reads unchanged
pages from that directory and makes a writable page on its first mutation.
Subsequent mutations to that page use the same writer-owned array. Freezing an
editor builds new directory paths for edited pages and publishes them; it does
not modify previously published pages. Entirely empty pages are removed.

The directory has eleven 32-way levels, covering nonnegative `long` slots.
An editor maintains a sorted map of changed pages, rather than copying the
directory for each row. Iteration traverses existing pages in slot order and
merges the writer's edited pages; gaps in the slot space do not require a
row-by-row scan. The table directory is copied at publication, not at every
statement.

A row identifier combines the table's existing UUID and a monotonically
allocated slot. Updates retain the identifier, duplicate rows have different
slots, and dropped and recreated tables have different UUIDs. Slots are not
reused during a table's lifetime, including after rollback. Identifiers are
internal and need not survive recovery. Cursors retain identifiers, rather
than identifying rows by their values.

## Statement and transaction lifecycle

A statement takes the existing single-writer role before reading its target.
Its draft records only changed slots and exposes a logical view combining
those changes with the writer's existing rows. Constraint and cascading
validation runs against that view. Expressions and subqueries still read the
pre-statement writer view. Only a successful draft is applied to the writer's
pages; an internal undo-stack checkpoint protects application of the draft.

Each applied slot change registers an undo action containing its previous row
reference and slot. The existing unit-of-work stack reverses actions for
statement failure, savepoint rollback and full rollback. It clears undo
actions on commit. Undo drops an edited page as soon as its contents once
again match its committed base, so rolling back a savepoint does not retain
newly empty pages unnecessarily. Automatic-number allocation remains separate and is not
rolled back. Table removal is staged with the unit of work; a confirmed drop
removes the table's pages from the committed directory.

The writer and its undo actions are confined to its session. Other sessions
capture the committed schema and row directory together under a short
publication monitor, then read the immutable snapshots without holding that
monitor. The journal write occurs before and outside the publication monitor.
Read-only confirmations do not wait for the journal writer. A failed journal
write leaves the writer open and does not publish its pages.

## Reclamation and persistence

Garbage collection reclaims obsolete pages and directory nodes once no
committed view, reader, cursor, backup or active transaction references them.
Completing a transaction clears its undo actions and editor map. Old snapshots
remain valid while held by a reader or backup. No off-heap allocation or
manual deallocation is used.

The journal format remains unchanged: a commit serializes the logical contents
of each changed table, and recovery rebuilds pages from the decoded rows.
Backup captures committed schema and row views together, and writes those views
after releasing the confirmation monitor. Whole-table journal work at commit
and recovery is deliberate and is not an incremental WAL.

## Deterministic accounting

`StoredRows.statistics()` is intended for the writer or a quiescent database.
It counts created/copied pages, copied page references, directory nodes,
currently retained edited page versions, active undo records and old-row
payload references, and recovery table materializations. A copied page counts
all 256 slots, including null slots. Directory copies are counted per radix
node and occur when an editor is frozen. The tests assert, for an initially
empty unconstrained table, at most `ceil(rows / 256)` edited pages, one undo
record per inserted row, zero copied row references and zero directory copies
before transaction end, and eleven directory-node copies per edited page at
commit. A full rollback of inserted pages drops them without directory copies.

These are deterministic storage-operation counts, not a byte-accurate heap
measurement. Query results and constraint checks can allocate independently.
Existing uniqueness and foreign-key validation still scan rows and may remain
quadratic over individual statements. Future exact indexes can map keys to
table-scoped row identifiers; future encodings can replace `Row` page entries
behind the logical view. Neither is implemented here.

## Reproducing the isolated workload

Build the chosen revision with `java -jar zb.jar`. Use its resulting
`zbo/zdb.jar` as the class path and this branch's benchmark source for both
revisions. For example:

```sh
java -Xms768m -Xmx768m --source 25 --class-path /path/to/zdb.jar \
  benchmarks/StorageWorkloads.java 10000 individual commit
```

The workload argument can be `individual`, `batch`, `incremental`, `update`,
or `delete`; the ending can be `commit` or `rollback`, except that incremental
loading commits each 10,000 rows. Batches contain 500 rows. Update and delete
seed the same unconstrained table in batches committed every 500 rows before
measurement, and then perform individual statements; their existing
unindexed predicate scans are included. Run each sample in a fresh JVM.
Output includes elapsed time, calling-thread allocation, current heap, GC
counts and time, and Linux process high-water RSS where available. It does not
isolate undo bytes from other allocations or measure native allocation.

The compatibility fixture was generated using
`test/fixtures/GenerateBaseline.java` with the PR #2 reference jar. Its
`zdb.log` SHA-256 is
`750285302530a8471fec4b0743f5412dfe88c338961cc10e92d917d8d52f13a8`;
`StorageRecoveryTest` copies the fixture before opening it.

## External benchmark reproduction

Build `rrobetti/java-embedded-db-benchmark` at
`4306b500efee2c3ee05f21f3ace31da1e2cb11e5` with Java 25. Set `ZDB_JAR`
to the absolute path of the ZDB revision to test and run:

```sh
python3 scripts/scenarios/ingestion_comparison.py --engines zdb \
  --sizes 1000,10000,50000,100000 --repetitions 3 \
  --payload 128 --batch-size 500 --incremental-interval 10000 \
  --memory-budget 4g --jvm-heap 768m --child-deadline 1800 --seed 42 \
  --output /path/to/new-results-directory
```

The base-row counts correspond to 7,000, 70,000, 350,000 and 700,000
physical rows. This benchmark also exercises existing constraint scans; it is
not a pure measurement of page storage.
