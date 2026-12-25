# Incremental transaction storage

Start with the picture and example below. Follow a flow if you want to see
what happens during a change or a commit. Read the later sections only when
you need the storage details or measurements.

## Layer 1: the big picture

ZDB stores rows in small pages instead of making a new list of the whole table
for every change. A transaction remembers individual changes so it can undo
them. Readers continue using the last committed version until the writer
commits.

This is a map of the parts, not the order in which they run:

```mermaid
flowchart LR
    app["Application"]
    disk["Database file<br/>(persistent database only)"]
    subgraph zdb["ZDB"]
        session["JDBC and session"]
        query["Queries"]
        changes["Row changes and checks"]
        storage["Paged row storage"]
        tx["Transactions and undo"]
        journal["Journal and recovery"]
    end
    app --> session
    session --> query
    session --> changes
    session --> tx
    query --> storage
    changes --> storage
    changes --> tx
    tx --> journal
    storage <-->|"capture and restore"| journal
    journal --> disk
```

### A small example

Suppose a committed table has two pages. A transaction changes a row on the
second page. ZDB makes a private copy of that page the first time the writer
changes it. The first page is still shared. Later changes use the writer's
copy while it is needed; they do not create a new page for each statement.

```mermaid
flowchart LR
    committed["Committed view"]
    writer["Writer's view"]
    shared["Page 1<br/>shared and unchanged"]
    old["Page 2<br/>committed"]
    edited["Page 2<br/>writer's copy"]
    committed --> shared
    writer --> shared
    committed --> old
    writer --> edited
    old -.->|"copied on first change"| edited
```

Another connection still reads the committed pages. If the writer commits,
new readers see the changed page; an existing reader can still use the old
one. If the writer rolls back, the committed pages remain unchanged.

## Layer 2: follow an operation

| What you want to understand | Start here |
|---|---|
| Insert, update, or delete rows | [Change rows](storage-change-flow.md) |
| Commit, roll back, or use a savepoint | [Finish a transaction](storage-transaction-flow.md) |
| Why the old approach used more memory | [Starting-point analysis](incremental-storage-baseline.md) |
| How much work and memory were measured | [Accounting and benchmarks](#layer-4-accounting-and-benchmarks) |

Each flow shows the normal path first, then the important exceptions and
links to the code. You can stop at the layer that answers your question. This
follows the [Knowledge in Layers approach](https://medium.com/@rogeriorobetti/knowledge-in-layers-seeing-the-big-picture-with-ojps-simplified-flow-diagrams-5f877b79915c)
and the [OJP flow-diagram conventions](https://github.com/Open-J-Proxy/ojp/blob/main/documents/designs/MAIN_FLOWS.md).

## Layer 3: how the storage works

### Pages and ownership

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

A row identifier combines the table's existing UUID and a slot number. For
example, two rows both containing `5` have different slots, so a cursor can
change the second row without changing the first. Updating a row keeps its
identifier. Dropping and recreating a table gives it a different UUID, even
when its name is the same. Slots are not reused during a table's lifetime,
including after rollback. These identifiers are internal and need not survive
recovery.

### Statement and transaction lifecycle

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
newly empty pages unnecessarily. Automatic-number allocation remains separate
and is not rolled back. Table removal is staged with the unit of work; a
confirmed drop removes the table's pages from the committed directory.

The writer and its undo actions are confined to its session. Other sessions
capture the committed schema and row directory together under a short
publication monitor, then read the immutable snapshots without holding that
monitor. The journal write occurs before and outside the publication monitor.
Read-only confirmations do not wait for the journal writer. A failed journal
write leaves the writer open and does not publish its pages.

### Reclamation and persistence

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

## Layer 4: accounting and benchmarks

### Deterministic accounting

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

### Reproducing the isolated workload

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

### Isolated measurements

The raw three-repetition samples are in
`benchmarks/results/incremental-storage-isolated.txt`. These used Java
25.0.5.1, a fixed 768 MiB heap and two available processors. The baseline
jar was built from `0a5acd0827e43febedf0a5acb0977d91c2b33061`; the
optimized jar contained this implementation. Other benchmark and test
processes ran concurrently on the shared machine, so timing and RSS are
noisy observations, not controlled speedup estimates.

The following values are medians, with the time range in parentheses.
Allocation is cumulative calling-thread allocation during the operations,
not peak or retained memory, and includes SQL and JDBC work. RSS is the
process high-water mark, including setup and the JVM. The raw samples also
contain operation rates, post-ending heap use, GC counts and GC duration.
Allocation rate can be calculated from allocation divided by operation time.

| Rows and workload | Version | Operation ms (range) | Allocation MiB | Peak RSS MiB |
|---|---|---:|---:|---:|
| 1,000 batch, commit | baseline | 347.8 (304.1–433.8) | 24.5 | 150.4 |
| 1,000 batch, commit | paged | 316.8 (269.6–363.8) | 19.1 | 156.0 |
| 1,000 update, commit | baseline | 822.1 (808.2–997.4) | 462.7 | 381.5 |
| 1,000 update, commit | paged | 1,300.2 (892.6–1,396.8) | 515.3 | 408.9 |
| 1,000 delete, commit | baseline | 692.4 (607.6–734.7) | 369.5 | 326.0 |
| 1,000 delete, commit | paged | 674.7 (632.8–734.3) | 267.9 | 258.0 |
| 10,000 individual, commit | baseline | 2,099.6 (1,565.6–2,535.3) | 711.3 | 457.1 |
| 10,000 individual, commit | paged | 788.2 (747.7–846.8) | 138.8 | 219.2 |
| 10,000 individual, rollback | baseline | 1,715.5 (1,670.3–1,917.0) | 711.1 | 481.8 |
| 10,000 individual, rollback | paged | 951.6 (791.5–998.6) | 138.8 | 206.6 |
| 20,000 incremental, commit | baseline | 4,629.0 (3,991.0–6,086.9) | 2,560.7 | 857.4 |
| 20,000 incremental, commit | paged | 1,077.4 (896.6–12,956.0) | 273.1 | 246.6 |
| 100,000 individual, commit | paged | 3,229.1 (3,096.4–9,856.9) | 1,289.3 | 593.6 |
| 100,000 individual, rollback | paged | 3,028.2 (2,769.0–3,210.7) | 1,291.3 | 590.7 |

The 100,000-row cases succeeded with the fixed heap; cumulative allocation
may exceed that heap as objects are reclaimed. No 100,000-row baseline
sample was attempted after the 20,000-row individual baseline failed in the
preliminary run. The deterministic counters establish bounded page copies
and linear undo-record counts, but do not measure retained bytes. The 80%
storage-and-undo-only allocation target remains unmeasured; the total-thread
figures above cannot establish it. The update samples also show increased
allocation, consistent with the remaining unindexed scans and adapter costs.

The compatibility fixture was generated using
`test/fixtures/GenerateBaseline.java` with the PR #2 reference jar. Its
`zdb.log` SHA-256 is
`750285302530a8471fec4b0743f5412dfe88c338961cc10e92d917d8d52f13a8`;
`StorageRecoveryTest` copies the fixture before opening it.

### External benchmark reproduction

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

### External measurements

The following are completed samples, not a complete capacity comparison.
The baseline and paged runs overlapped with each other and other
work on a shared two-processor environment, so their times and RSS are not
controlled comparisons. Java was 25.0.5.1; the configured budget was 4 GiB
and heap 768 MiB. The runner reported an effective budget of 4,006,172,672
bytes. Times are ingestion medians and ranges; RSS is sampled peak loading
RSS. Rows/second is derived from the physical row count and load time.

| Version and mode | Rows | Samples | Load seconds (range) | Rows/s median | Peak RSS MiB median (range) |
|---|---:|---:|---:|---:|---:|
| baseline, single transaction | 7,000 | 3 | 4.20 (4.17–4.25) | 1,665.2 | 605.4 (573.4–613.2) |
| paged, single transaction | 7,000 | 3 | 11.44 (10.96–16.61) | 612.1 | 359.0 (325.1–443.5) |
| baseline, incremental | 7,000 | 3 | 7.80 (5.37–8.53) | 897.4 | 604.6 (522.4–622.0) |
| paged, incremental | 7,000 | 3 | 4.68 (4.59–4.79) | 1,494.7 | 354.5 (327.9–362.4) |
| baseline, incremental | 70,000 | 3 | 389.10 (386.86–629.82) | 179.9 | 874.2 (871.1–874.7) |
| paged, single transaction | 70,000 | 3 | 456.14 (451.96–471.27) | 153.5 | 469.1 (453.4–519.2) |
| paged, incremental | 70,000 | 3 | 412.78 (405.67–415.09) | 169.6 | 380.8 (367.1–424.0) |

The baseline single-transaction 70,000-row attempt failed with an
`OutOfMemoryError` after the supervisor last observed 39,000 loaded rows;
the runner stopped that mode's larger sizes. The baseline incremental
350,000-row attempt also failed with OOM, after the last observed 27,500
rows, so the runner skipped its 700,000-row case. Its largest completed
configured size was 70,000 rows. The paged 70,000-row single-transaction
samples all completed and validated. Its 350,000-row attempt reached the
1,800-second child deadline after the supervisor last observed 53,500 loaded
rows; the runner skipped its 700,000-row case. All paged incremental samples
through 70,000 rows completed and validated. Its first 350,000-row attempt
also reached the 1,800-second deadline, after the supervisor last observed
56,500 loaded rows. The runner did not attempt further repetitions at that
size or the 700,000-row case. The largest completed paged size in both modes
was 70,000 rows. The available raw capacity summaries are under
`benchmarks/results/external-*.csv`. The external runner
does not provide Java heap, allocation, GC or undo-history metrics in these
reports; those are not inferred from RSS. See the isolated workload and
deterministic accounting above for the available measurements.
