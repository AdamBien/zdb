---
name: Performance or memory
about: zdb is too slow, takes too much memory, or could be improved in either
---

<!-- A wrong result is a bug, even when the statement is slow too: use the template "Bug". -->

## What is too slow or takes too much memory
<!-- One sentence: "DELETE without a condition takes 0.8 s on 16,000 rows" -->

Kind: slow | slower with more rows | too much memory | memory keeps growing

## Reproduction
<!-- One Java file that runs with `java -cp zdb.jar Slow.java`, with made-up data.
     If that is not possible: CREATE TABLE with keys and indexes, and the exact statements. -->

- Rows per table, and typical length of the texts:
- Database: in memory | on disk
- Transactions: auto-commit | about … statements per commit
- Connections or threads at the same time:

## Measured
<!-- The same work at three sizes, each 4 times the one before.
     For memory, the heap after 1,000, 2,000 and 4,000 repetitions instead. -->

| Rows or repetitions | Time or heap |
|---|---|
|  |  |
|  |  |
|  |  |

## Needed
<!-- What would be good enough, and what for? "Below 50 ms, it runs on every request" -->

## Environment

- zdb version, and the last version without the problem, if known:
- Java version, operating system, processors, -Xmx:

## Profile (optional)
<!-- Record with `java -XX:StartFlightRecording=filename=app.jfr,settings=profile -cp zdb.jar Slow.java`
     and paste the output of `zprofile app.jfr`, see https://github.com/AdamBien/zdb#profiling
     For memory, also of `jfr print --events Usage,GCHeapSummary app.jfr`
     Do not attach app.jfr: a recording can hold environment variables and system properties, such as passwords. -->

## Idea (optional)
<!-- A suspected cause or a proposed change -->
