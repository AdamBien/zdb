---
name: Bug
about: zdb gives a wrong answer, a wrong error, or loses data
---

<!-- Too slow or too much memory, with a right result: use the template "Performance or memory". -->

## What is wrong
<!-- One sentence: "SELECT with ORDER BY puts missing values first" -->

Kind: wrong result | wrong error | rejected statement that Derby accepts | data lost or unreadable after a start

## Reproduction
<!-- One Java file that runs with `java -cp zdb.jar Wrong.java`, or the SQL statements from CREATE TABLE on,
     with made-up data. As few statements as possible. -->

- Database: in memory | on disk
- Transactions: auto-commit | commit by the application
- Connections or threads at the same time:

## Result

- zdb answers: <!-- rows, or SQL state and text of the error -->
- Expected:
- Why: <!-- Derby's answer with its version, a link to its manual, or zdb's README -->

## Environment

- zdb version, and the last version without the problem, if known:
- Java version, operating system, default locale:

## Only for a database on disk
<!-- Do not attach zdb.log: it holds your data. -->

- How the application ended before: normally | killed | full disk
