# Rounds

Each round is one change of zdb for speed or memory, measured before and after with `zdbRound`.
Write the expectation before the change, and the decision, kept or discarded and why, after the check.

## 01 release the rows of a removed table
- Date: 2026-12-30
- Environment: Java 25.0.4.1+8-LTS, Linux aarch64, 8 processors
- Workload: create, fill and drop a table
- Expectation: heap confirmed of the workload falls from 1.7 MB to below 0.6 MB, because no row of a removed table stays; its rate rises, because `StoredRows.replace` (42 %) no longer copies an entry per removed table; no other metric changes
- Decision: kept. Heap confirmed falls from 1,676 KB to 1 KB; no metric got worse. The rate in `zdbBench` stays within the noise, since it removes too few tables for the copying to matter; in the longer profile it doubles, from 3,639 to 7,413 operations per second

### Before
```
create, fill and drop a table: 3,639 operations per second, 717 runs, 98% of the time in the benchmark
zdb method                                    own time  with calls  allocation
StoredRows.replace                                 42%         42%         26%
OpenSession.words                                  13%         14%          6%
Lexer.next                                          9%         12%         10%
Changes.add                                         5%         61%         13%
Lexer$Token.is                                      5%          5%          0%
Changes.newRow                                      5%         11%          7%
Values.size                                         4%          4%          8%
Lexer.tokens                                        2%         14%          1%
Lexer.delimited                                     2%          2%          4%
Changes$Draft.value                                 1%          1%          0%
Values.whole                                        1%          1%          0%
QuestionReader.number                               1%          1%          1%
Changes.references                                  1%          1%          0%
Schema.copy                                         1%          1%          0%
Row.<init>                                          1%          1%          6%
```

### Result
```
         benchmark                       metric                            before       after   change
better   create, fill and drop a table   heap confirmed                  1,676 KB        1 KB    -100%
unclear  rows of a subquery              in-memory rate                      26.1        23.2     -11%
unclear  group and count                 in-memory rate                    12,318      13,597     +10%
1 better, 0 worse, 2 unclear, 46 noise
unclear: measure again and pass all files of a version, separated by commas

create, fill and drop a table: 7,413 operations per second, 1468 runs, 99% of the time in the benchmark
zdb method                                    own time  with calls  allocation
OpenSession.words                                  21%         21%          6%
Lexer.next                                         12%         19%         12%
Lexer$Token.is                                     12%         12%          0%
Values.size                                        10%         10%          6%
Changes.add                                         9%         33%         12%
Changes.newRow                                      9%         20%          9%
QuestionReader.number                               4%          4%          5%
Lexer.delimited                                     3%          4%          8%
Lexer.add                                           3%          3%          7%
Lexer.tokens                                        2%         21%          1%
SentStatement.isQuestion                            2%          2%          4%
Calculation.value                                   2%          2%          0%
Lexer.digits                                        1%          1%          0%
Schema.copy                                         1%          2%          0%
QuestionReader.predicate                            1%         10%          0%
```

## 02 release closed cursors
- Date: 2026-12-30
- Environment: Java 25.0.4.1+8-LTS, Linux aarch64, 8 processors
- Workload: cursors, one unit of work
- Expectation: heap open of the workload falls from 22 MB to below 1 MB, because a closed cursor no longer stays until the unit of work ends; no other metric changes
- Decision: kept. Heap open falls from 22,741 KB to 377 KB; every other metric stays within the noise

### Before
```
cursors, one unit of work: 1,287 operations per second, 254 runs, 99% of the time in the benchmark
zdb method                                    own time  with calls  allocation
Scope.resolve                                      58%         58%         68%
Calculation.value                                   8%         65%          0%
Row.<init>                                          7%          7%         15%
Answering.selected                                  6%         80%          2%
Answering.arranged                                  6%         99%          0%
Answering.projected                                 5%         71%          7%
Answering.mark                                      5%         12%          2%
Answering.namedRows                                 2%          2%          0%
Scope.with                                          1%          1%          3%
Answering.plan                                      1%          1%          0%
StatedQuestions.openCursor                          0%         51%          0%
OpenSession.openCursor                              0%         51%          0%
SentStatement.rowsOf                                0%         51%          0%
Session.run                                         0%         51%          0%
Session.answerless                                  0%         51%          0%
```

### Result
```
         benchmark                       metric                            before       after   change
better   cursors, one unit of work       heap open                      22,741 KB      377 KB     -98%
1 better, 0 worse, 0 unclear, 48 noise

cursors, one unit of work: 1,321 operations per second, 261 runs, 99% of the time in the benchmark
zdb method                                    own time  with calls  allocation
Scope.resolve                                      57%         57%         73%
Row.<init>                                          9%          9%          5%
Answering.projected                                 6%         70%          9%
Calculation.value                                   6%         63%          0%
Answering.mark                                      6%         15%          2%
Answering.selected                                  5%         79%          2%
Answering.arranged                                  4%         98%          0%
Answering.namedRows                                 4%          4%          0%
Answering.plan                                      1%          1%          0%
Answering.sourceRows                                0%          4%          0%
OpenConnection.run                                  0%         51%          0%
OpenSession.answer                                  0%         51%          0%
OpenSession.run                                     0%         51%          0%
StatedQuestions.askQuestion                         0%         51%          0%
SentStatement.rowsOf                                0%         49%          0%
```

## 03 write every byte of a confirmation
- Date: 2026-12-31
- Environment: Java 25.0.4.1+8-LTS, Linux aarch64, 8 processors
- Workload: insert, each confirmed
- Expectation: no metric changes. This is a bug fix: a confirmation that storage takes only in part must be rejected and cut off, which costs one more file size lookup per confirmation
- Decision: kept. No metric got worse, and the rates of `insert, each confirmed` stay within the noise. The fix also covers a start on full storage, which replaced the journal file by an incomplete one and so lost every table

### Before
```
insert, each confirmed: 78,201 operations per second, 3719 runs, 95% of the time in the benchmark
zdb method                                    own time  with calls  allocation
Row.key                                            43%         43%         62%
Changes.requireDistinct                            21%         64%         22%
Changes.references                                  7%          7%          3%
Changes.add                                         4%         84%          1%
OpenSession.words                                   3%          4%          3%
Calls.answerOf                                      3%        100%          0%
StatementEvent$Kind.of                              2%          2%          0%
Table.column                                        2%          2%          0%
Changes.check                                       1%         74%          0%
Changes.requireColumns                              1%          3%          0%
Lexer.next                                          1%          2%          0%
Changes.newRow                                      1%          1%          0%
Changes.requireDistinctKeys                         0%         65%          0%
Table.firstUnknownColumn                            0%          2%          0%
OpenSession.recorded                                0%         95%          1%
```

### Result
```
         benchmark                       metric                            before       after   change
unclear  cursors, one unit of work       persistent rate                    1,303       1,143     -12%
unclear  rows of a subquery              in-memory rate                      22.2        24.9     +12%
unclear  insert                          in-memory rate, 4000 rows          2,828       2,539     -10%
unclear  insert                          in-memory rate, 16000 rows           684         753     +10%
0 better, 0 worse, 4 unclear, 45 noise
unclear: measure again and pass all files of a version, separated by commas

insert, each confirmed: 74,911 operations per second, 3551 runs, 95% of the time in the benchmark
zdb method                                    own time  with calls  allocation
Row.key                                            45%         45%         47%
Changes.requireDistinct                            22%         68%         19%
Changes.references                                  6%          6%          9%
Changes.add                                         5%         88%          2%
OpenSession.words                                   2%          3%          4%
StatementEvent$Kind.of                              2%          2%          1%
Table.column                                        2%          2%          2%
Calls.answerOf                                      1%        100%          0%
Changes.requireColumns                              1%          4%          0%
StoredRows.replace                                  1%          1%          0%
Changes$Draft.put                                   1%          1%          0%
Table.firstUnknownColumn                            1%          3%          0%
Lexer.next                                          1%          1%          0%
Changes.target                                      1%          1%          0%
Changes.check                                       0%         75%          0%
```

## 04 resolve columns once
- Date: 2026-12-31
- Environment: Java 25.0.4.1+8-LTS, Linux aarch64, 8 processors
- Workload: select by key, 16000 rows
- Expectation: `select by key` in the largest table at least 50 % faster, joins and other questions with a condition faster too, `Scope.resolve` below 15 % of the time, no metric worse. Changes are not faster, since their time goes into other methods.
- Decision: kept. `select by key` is 3.5 times as fast in the largest table, joins 2.9 times, and `Scope.resolve` fell from 54 % to 7 % of the time. Updates by key are about 40 % faster too, which was not expected: they look for their row with the same condition. `insert` with 1000 rows, reported as worse, is not: measured alone, four times each in turn, it differs by less than 1 %, and so does `insert, one unit of work`.

### Before
```
select by key, 16000 rows: 765 operations per second, 73 runs, 95% of the time in the benchmark
zdb method                                    own time  with calls  allocation
Scope.resolve                                      54%         54%         98%
Calculation.value                                  20%         88%          0%
Calculation.holds                                  11%         88%          0%
Answering.namedRows                                 6%          6%          1%
Answering.selected                                  4%         99%          0%
Calculation.compared                                3%         80%          0%
Scope.with                                          2%          2%          1%
Answering.sourceRows                                0%          6%          0%
```

### Result
```
         benchmark                       metric                            before       after   change
unclear  insert, one unit of work        in-memory rate                     9,079       7,494     -17%
better   select by key                   in-memory rate                     5,589      17,312    +210%
better   select by key                   persistent rate                    5,639      17,314    +207%
better   count and sum of all rows       in-memory rate                     5,061      11,710    +131%
better   count and sum of all rows       persistent rate                    5,054      11,947    +136%
better   update by key, one unit of work in-memory rate                     2,584       3,615     +40%
better   update by key, one unit of work persistent rate                    2,578       3,658     +42%
better   cursors, one unit of work       in-memory rate                     1,291       3,304    +156%
better   cursors, one unit of work       persistent rate                    1,296       3,296    +154%
better   join                            in-memory rate                      18.1        52.5    +191%
better   rows of a subquery              in-memory rate                      23.7        63.2    +167%
better   sort by text                    in-memory rate                     4,501       6,873     +53%
better   group and count                 in-memory rate                    13,008      25,379     +95%
better   select by another column        in-memory rate                    22,020      58,777    +167%
better   select by key                   in-memory rate, 1000 rows          9,459      33,177    +251%
better   select by key                   in-memory rate, 4000 rows          2,610       7,821    +200%
better   select by key                   in-memory rate, 16000 rows           704       2,433    +246%
better   update by key                   in-memory rate, 1000 rows          5,278       7,225     +37%
better   update by key                   in-memory rate, 4000 rows          1,474       2,141     +45%
better   update by key                   in-memory rate, 16000 rows           322         449     +40%
worse    insert                          in-memory rate, 1000 rows         10,910       9,755     -11%
better   insert                          in-memory rate, 16000 rows           653         723     +11%
20 better, 1 worse, 1 unclear, 27 noise
unclear: measure again and pass all files of a version, separated by commas

select by key, 16000 rows: 2,248 operations per second, 213 runs, 95% of the time in the benchmark
zdb method                                    own time  with calls  allocation
Calculation.value                                  38%         62%          0%
Answering.namedRows                                18%         18%          9%
Calculation.holds                                  15%         65%          0%
Answering.selected                                 11%         98%          0%
Scope.resolve                                       7%          7%         50%
Scope.with                                          5%          5%         41%
Calculation.compared                                4%         40%          0%
Answering.sourceRows                                0%         18%          0%
```

## 05 never write behind a partial entry
- Date: 2026-12-31
- Environment: Java 25.0.4.1+8-LTS, Linux aarch64, 8 processors
- Workload: insert, each confirmed
- Expectation: a bug fix, so no metric changes. A confirmation asks for the length of the file already, now it also compares it
- Decision: kept. No metric got worse. The unclear `insert, one unit of work` ran in memory, where no journal is written. The bug: a partial entry that could not be cut stayed in the journal, and entries behind it made the database unreadable after the next start. Found on macOS, where a file size limit also prevents the cut

### Before
```
insert, each confirmed: 69,467 operations per second, 3189 runs, 92% of the time in the benchmark
zdb method                                    own time  with calls  allocation
Row.key                                            42%         42%         60%
Changes.requireDistinct                            23%         65%         19%
Changes.references                                  6%          6%          4%
Changes.add                                         4%         87%          1%
OpenSession.words                                   3%          3%          4%
Calls.answerOf                                      2%        100%          1%
Table.column                                        2%          2%          0%
StoredRows.replace                                  2%          2%          0%
StatementEvent$Kind.of                              2%          2%          0%
Changes.check                                       1%         74%          0%
Lexer.next                                          1%          2%          0%
Changes$Draft.put                                   1%          1%          0%
Changes.requireColumns                              1%          3%          0%
Changes.newRow                                      1%          2%          0%
Lexer.tokens                                        1%          2%          2%
```

### Result
```
         benchmark                       metric                            before       after   change
unclear  insert, one unit of work        in-memory rate                     8,241       7,355     -11%
0 better, 0 worse, 1 unclear, 48 noise
unclear: measure again and pass all files of a version, separated by commas

insert, each confirmed: 75,301 operations per second, 3588 runs, 95% of the time in the benchmark
zdb method                                    own time  with calls  allocation
Row.key                                            43%         43%         60%
Changes.requireDistinct                            24%         67%         21%
Changes.references                                  8%          8%          6%
Changes.add                                         4%         89%          2%
OpenSession.words                                   2%          2%          1%
Table.column                                        2%          2%          1%
Calls.answerOf                                      1%        100%          1%
StatementEvent$Kind.of                              1%          1%          0%
Changes.check                                       1%         77%          0%
Changes.newRow                                      1%          2%          0%
Changes$Draft.put                                   1%          1%          2%
Lexer.next                                          1%          1%          0%
Changes.target                                      1%          1%          0%
Table.firstUnknownColumn                            0%          2%          0%
Changes.requireDistinctKeys                         0%         68%          0%
```
