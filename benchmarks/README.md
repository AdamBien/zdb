# What the rounds achieved

Each change of zdb for speed or memory is a round with [zround](https://github.com/AdamBien/zround): profile a workload, write down the expected gain, make one change, measure before and after on the same machine, then keep or discard it. A coding agent runs the rounds with the [`/performance-round`](https://github.com/AdamBien/airails/tree/main/java/performance-round) skill from [airails.dev](https://airails.dev). The steps are in [Performance changes](../README.md#performance-changes), the profiles, measurements and decisions in [`rounds.md`](rounds.md).

## Gains

| Round | Cause, found in the profile or in the heap | Metric | Before | After | Gain |
|---|---|---|---|---|---|
| 01 | the rows of a removed table stayed in memory | heap after 50 removed tables | 1,676 KB | 1 KB | almost all |
| 02 | a closed cursor stayed until its transaction ended | heap in an open transaction | 22,741 KB | 377 KB | 98 % less |
| 04 | the place of a column was looked up again for every row | select by key, 16,000 rows | 704 ops/s | 2,433 ops/s | 3.5 times |
| 04 | | join | 18.1 ops/s | 52.5 ops/s | 2.9 times |
| 04 | | group and count | 13,008 ops/s | 25,379 ops/s | 2.0 times |
| 06 | the key of every row was built with two streams | insert, 4,000 rows | 2,889 ops/s | 5,775 ops/s | 2.0 times |
| 06 | | insert, 16,000 rows | 735 ops/s | 1,172 ops/s | 1.6 times |
| 06 | | update by key, 16,000 rows | 562 ops/s | 813 ops/s | 1.4 times |
| 07 | each row of the table was searched in the list of the rows to delete | delete all rows, 2,200 rows | 119,206 rows/s | 7,892,848 rows/s | 66 times |

- The table shows a selection; `rounds.md` lists every metric that changed.
- All rates are in memory, in operations per second. A commit to disk mostly waits for the disk, and no round has made that faster.
- Compare only within a row. Rounds 01 to 05 and 07 ran on Linux with 8 processors, round 06 on a Mac with 18, so the gains of different rounds cannot be multiplied.

Rounds 03 and 05 fixed bugs on the path of every commit. They were expected to change no metric, and none got worse.

## What the loop prevented

- **A false alarm.** Round 04 reported inserts into 1,000 rows as 11 % slower. Measured alone, they differ by less than 1 %.
- **An overlooked gain.** Round 06 reported only an unclear 13 % for its own workload, because the two measurements before the change were far apart. Measured alone, it is 57 % faster.
- **An unnoticed side effect.** Round 04 was meant for questions, but updates by key became about 40 % faster too, because they find their row with the same condition.
