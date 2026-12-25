# Transaction storage baseline

This describes the starting point at `0a5acd0827e43febedf0a5acb0977d91c2b33061`,
not an implementation of incremental storage.

## Mutation and rollback

`Changes.Draft` reserves the single writer role, reads the writer's rows, and
builds replacement lists for each table touched by a statement. It validates
the proposed table views, including cascades and references, before passing
them to `StoredRows.replace`. Each replacement copies the table directory and
registers an undo callback holding the previous directory. Consequently,
successive single-row inserts retain all preceding table lists until the unit
of work ends.

`Session.ask` records the undo-stack position before a statement and undoes
back to that position on a runtime failure. Savepoints also use stack positions;
rollback executes callbacks in reverse order. `UnitOfWork.finish` clears undo
callbacks, while full rollback runs and removes them. Automatic numbers are
managed separately and are not returned by rollback.

## Visibility and durability

`StoredRows` and `Definitions` each maintain separately published committed
and writer-local states. `RunningWork` grants one writer role, with the
configured timeout. Other units normally read the committed state, while the
writer reads its current state.

`RunningWork.confirm` calls the journal before running end callbacks that
publish changes; a journal failure leaves the unit open. The journal encodes
whole contents of changed tables. Recovery restores those rows and definitions
from the existing format. Backup captures definitions and committed rows under
`betweenConfirmations`, then writes the captured change outside that monitor.

Ordinary query construction reads definitions and rows separately and does not
use `betweenConfirmations`. Any replacement must establish a coherent
schema-and-row publication boundary without holding a global lock through a
query or journal write. Cursor state also retains stored `Row` references and
uses them for positioned changes; stable identity must account for duplicate
values and cursor lifetime.

## Baseline verification

The unmodified reference revision passed all 18 discovered test classes using
Java 25.0.5.1, `zb` 2026.10.23.02 and `zunit` 2026-04-17.3. No performance
claims for a new implementation can be made yet.

## Preliminary isolated measurements

`benchmarks/IndividualInserts.java` executes individual prepared inserts into
an unconstrained in-memory table in one transaction. Run a fresh JVM for each
sample after building the baseline:

```sh
java -Xms768m -Xmx768m --source 25 --class-path zbo/zdb.jar \
  benchmarks/IndividualInserts.java 10000 commit
```

Replace `commit` with `rollback` to measure the other ending. The benchmark
checks the resulting row count. The allocation counter covers all allocations
on the calling thread during insertion, including SQL and JDBC overhead; it is
not a retained-memory or storage-only counter.

On an AMD EPYC 9V74 environment with two available processors, Java 25.0.5.1
and a 768 MiB fixed heap, three fresh JVMs per case gave:

| Rows | Ending | Insert allocation median (range), bytes | Insert time median (range), ms |
|---:|---|---:|---:|
| 1,000 | commit | 24,284,344 (24,282,976–24,284,344) | 164.403 (142.509–175.614) |
| 2,000 | commit | 56,347,232 (56,347,232–56,348,400) | 218.346 (185.410–233.482) |
| 10,000 | commit | 744,209,752 (744,103,376–744,497,880) | 757.009 (747.115–758.555) |
| 1,000 | rollback | 24,284,344 (24,283,032–24,284,344) | 164.616 (144.575–168.613) |
| 2,000 | rollback | 56,347,136 (56,347,136–56,347,232) | 200.490 (198.794–223.165) |
| 10,000 | rollback | 744,202,224 (744,200,976–744,329,072) | 791.308 (749.567–820.766) |

One 20,000-row commit attempt failed during insertion with
`OutOfMemoryError: Java heap space`; the number inserted before failure was
not measured. This is not a maximum-successful-size measurement. RSS,
retained history, GC, allocation rates, larger cases and the external benchmark
were not measured. These preliminary results are not a baseline comparison
with an optimized implementation.

At this baseline revision, paged storage, incremental undo and accounting were
not implemented; see `incremental-storage.md` for the subsequent design.
