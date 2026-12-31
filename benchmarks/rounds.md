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
