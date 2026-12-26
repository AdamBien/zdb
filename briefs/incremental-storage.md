# How ZDB reads and changes rows

ZDB keeps rows in memory in pages. A writer changes its own view; other
connections read committed data. For a persistent database, the journal
keeps committed changes on disk.

## Locks at a glance

**There is one exclusive writer role per database**, not one per table, page,
or row. Even writes to different tables must take turns. The first change
reserves this role until the transaction commits or rolls back. Another writer
waits, then gets a lock-timeout error if the configured limit expires
(60 seconds by default, configurable with `zdb.wait.limit`).

This design keeps transactions simple: there are no competing row-level
writers or row-lock deadlocks. The trade-off is that writes cannot run in
parallel, even on unrelated tables. Readers can use committed data while the
writer works.

An explicit `LOCK TABLE ... IN EXCLUSIVE MODE` also reserves the
database-wide writer role; it does not create independent table-level write
concurrency. `LOCK TABLE ... IN SHARE MODE` is accepted but has no effect.
The lock diagnostic table can still report an explicit table lock.

## Update: exclusive write flow

This shows an update with automatic commit disabled. Inserts and deletes
follow the same pattern.

```mermaid
flowchart TD
    A["UPDATE requested"] --> B["Reserve database-wide writer role"]
    B --> C["Draft changes and check constraints"]
    C --> D["Change private pages and record undo"]
    D --> E["Return row count; transaction stays open"]
    E --> F["COMMIT requested"]
    F --> G["Write and force journal to disk"]
    G --> H["Briefly lock publication and publish schema + rows"]
    H --> I["Release writer role"]
```

- A failed statement leaves earlier successful statements in the transaction
  intact. Rollback uses undo records to reverse changes; rollback to a
  savepoint reverses only later changes.
- With automatic commit on, commit happens before the statement returns.
- The journal step applies to persistent databases. The existing journal format
  records the logical contents of changed tables, not individual page edits.
  Recovery reads the journal and rebuilds the pages. A journal failure does
  not publish the new view; a manual transaction remains open.
- Journal writing happens **before and outside** the publication lock, so
  ordinary readers do not wait for disk I/O. Backup captures committed data,
  not the writer's uncommitted changes.

## Read: shared committed view

```mermaid
flowchart TD
    A["SELECT requested"] --> B["Briefly lock publication"]
    B --> C["Capture schema and row views together"]
    C --> D["Release publication lock"]
    D --> E["Read captured pages and return results"]
```

This is a shared **view**, not a shared lock held for the query. Readers do
not acquire the writer role or hold table, page, or row locks. A reader can
briefly wait while a commit publishes its views, but not while the writer
changes pages or writes the journal. A later statement can see a newer
commit; a writer reads its own uncommitted changes. A previously captured
committed view remains usable.

## Pages and ownership

A page holds up to 256 row slots. Published pages are not changed. When the
writer first changes an existing page, it copies that page and edits its
private copy; unchanged pages are shared.

```mermaid
flowchart LR
    R["Reader: committed view"] --> P1["Page 1: unchanged"]
    W["Writer: private view"] --> P1
    R --> P2["Page 2: original"]
    W --> P3["Page 2: edited copy"]
    P2 -.->|copy on first change| P3
```

On commit, the edited pages become part of the new committed view. On
rollback, undo restores the writer's changes; unused copies can be discarded.
Old pages remain available while a reader or backup still needs them. Each
row has a table-scoped internal ID, so identical row values remain distinct.

Previously, each statement replaced whole-table lists, and undo retained
earlier lists. Now undo records individual slot changes. This reduces copying,
but queries and some constraint checks still scan rows, and the journal still
writes whole changed tables at commit.

## Measurements and limits

- Deterministic tests check one undo record per inserted row, no copies of
  existing row references for initial inserts, and bounded page and directory
  work. These are counts, not measurements of retained bytes.
- Three isolated 10,000-insert commit samples had median calling-thread
  allocations of 711.3 MiB before and 138.8 MiB with pages. These include SQL
  and JDBC allocations, so they do **not** establish the 80%
  storage-and-undo-only target. Individual update samples allocated more with
  pages. See [isolated samples](../benchmarks/results/incremental-storage-isolated.txt).
- The external benchmark completed and validated three 70,000-row paged runs
  in each transaction mode. The baseline single-transaction run failed with
  OOM after 39,000 rows were last observed. Paged 350,000-row attempts in
  both modes reached the 1,800-second deadline; larger cases were skipped.
  The runs shared the machine, so their times and RSS are not controlled
  speedup comparisons. See the [raw external results](../benchmarks/results/).

To reproduce the isolated workload, build the revision under test with
`java -jar zb.jar`, then run each sample in a fresh JVM:

```sh
java -Xms768m -Xmx768m --source 25 --class-path /path/to/zdb.jar \
  benchmarks/StorageWorkloads.java 10000 individual commit
```

Workloads are `individual`, `batch`, `incremental`, `update`, or `delete`;
the ending is `commit` or `rollback` (incremental commits every 10,000 rows).
The external benchmark uses `rrobetti/java-embedded-db-benchmark` at
`4306b500efee2c3ee05f21f3ace31da1e2cb11e5`:

```sh
python3 scripts/scenarios/ingestion_comparison.py --engines zdb \
  --sizes 1000,10000,50000,100000 --repetitions 3 \
  --payload 128 --batch-size 500 --incremental-interval 10000 \
  --memory-budget 4g --jvm-heap 768m --child-deadline 1800 --seed 42 \
  --output /path/to/new-results-directory
```

Set `ZDB_JAR` to the absolute path of the built revision. Base-row counts
correspond to 7,000, 70,000, 350,000 and 700,000 physical rows. The external
results do not measure heap allocation, GC, or undo-history bytes.

## Code

- [Writer role and publication](../src/main/java/airhacks/zdb/transactions/control/RunningWork.java)
- [Changes and validation](../src/main/java/airhacks/zdb/rows/control/Changes.java)
- [Pages and undo](../src/main/java/airhacks/zdb/rows/control/StoredRows.java)
- [Journal](../src/main/java/airhacks/zdb/recovery/control/StoredJournal.java)
