# zdb

A relational database that runs inside a Java application: one jar of 355 kB, no dependencies, no server. The application defines, changes and queries its data in a SQL subset, in isolated all-or-nothing units of work whose confirmed changes survive a crash.

The application reaches zdb through JDBC, the standard database interface of Java, or through zdb's own sessions.

The vision: zdb is the memory of an agent such as [zsmith](https://github.com/AdamBien/zsmith). The agent stores and recalls what it knows in plain SQL, a language it already speaks, so it needs no memory API to learn. The SQL subset is the one Apache Derby supports, so an agent reads the schema from the built-in tables and writes its queries on the fly.

zdb is built from specs. [Apache Derby](https://db.apache.org/derby/) is the reference for behavior: for every supported statement, zdb returns the result Derby's tests record or expect. Derby's ideas and code are reused where they fit a spec.

zdb was created live during the [airhacks.live](https://airhacks.live) workshop [LLM-Assisted Legacy System Migration to Modern Java](https://workshops.adam-bien.com/llm-assisted-legacy-system-migration-to-modern-java.htm) on Thursday, December 17th, 2026.

## SQL subset

The subset follows Derby: SQL:1999 and later standards where Derby supports them, and Derby's own useful features such as indexes. A statement Derby supports and its tests answer is kept; it is dropped only where it makes building zdb more complex than its use justifies. Conforming to a whole standard is not a goal: what Derby does not support, zdb does not support.

The reference is all of Derby's tests: its recorded outputs and the results its test classes expect. The supported statements are not listed yet.

## Example uses

zdb serves any application that keeps its data in its own process. Three examples:

| Use | What zdb stores and answers |
|---|---|
| Agent memory | facts, decisions and notes an agent keeps across sessions; recalled with queries the agent writes itself |
| Issue trackers | issues, their states, links and history; each change is one unit of work |
| Search engines | documents and their index terms as tables; a search is a query over them |

<!-- sbce:generated:start — projection of the specs; do not edit; `apply` regenerates from the system doc + per-BC package docs -->
> Keep an application's relational data inside the application itself, defined, changed and queried in a small SQL subset, in isolated all-or-nothing units of work whose confirmed changes survive a crash.

**Vision:** An agent stores and recalls what it knows with nothing but the SQL it already knows.

## Capabilities
- **schema** — keep every definition the application makes and answer what exists and how it is defined through built-in tables · [`spec`](src/main/java/airhacks/zdb/schema/package-info.java)
- **rows** — add, change and remove rows and keep every row in line with the definition of its table · [`spec`](src/main/java/airhacks/zdb/rows/package-info.java)
- **query** — answer a question in the SQL subset with the rows that Derby gives for the same statement · [`spec`](src/main/java/airhacks/zdb/query/package-info.java)
- **transactions** — apply all changes of a unit of work or none, and hide unfinished changes from other units of work · [`spec`](src/main/java/airhacks/zdb/transactions/package-info.java)
- **recovery** — keep every confirmed change on host storage and restore the last confirmed state when the application starts the database · [`spec`](src/main/java/airhacks/zdb/recovery/package-info.java)
- **sessions** — give the application a session on a running database that takes every statement of the SQL subset, keeps its state between statements, and answers each statement in one shape · [`spec`](src/main/java/airhacks/zdb/sessions/package-info.java)
- **jdbc** — give the application a connection for a connection address that starts the named database when needed and exposes everything zdb offers through the standard database interface of the platform · [`spec`](src/main/java/airhacks/zdb/jdbc/package-info.java)

## Components
<!-- projection of the system doc's ## Components wiring; edges = declared calls; never inferred from code -->
```mermaid
flowchart TD
    schema --> transactions
    transactions -. reads definitions .-> schema
    transactions --> recovery
    transactions --> configuration
    rows --> schema
    rows --> transactions
    rows --> query
    query --> schema
    query --> rows
    query --> transactions
    recovery --> schema
    recovery --> rows
    recovery --> transactions
    sessions --> schema
    sessions --> rows
    sessions --> query
    sessions --> transactions
    sessions --> recovery
    jdbc --> recovery
    jdbc --> sessions
    jdbc --> schema
```

An arrow reads "may call".
<!-- sbce:generated:end -->

## Invariants

- Every request is a statement in the SQL subset.
- Every statement in the subset is one Derby supports; zdb adds no syntax of its own.
- No row violates a constraint its table defines.
- A confirmed change survives a crash; an unconfirmed one leaves no trace.
- Defining, changing or removing a table or view belongs to its unit of work and is undone with it.

## Out of scope

- SQL that Derby does not support, standard or not: conforming to a whole standard is not a goal.
- SQL that none of Derby's tests answers: there is nothing to check zdb's answer against.
- A Derby feature whose cost in building zdb outweighs its use: zdb stays small.
- Stored logic: procedures, functions and triggers are not supported; logic stays in the application.
- Remote access: the only client is the application in whose process zdb runs.
- Users and permissions: whoever runs the application may do everything.
- Derby compatibility: existing Derby databases, the DRDA protocol and Derby clients are not served. Only Derby's answers on the subset are the reference.

## Status

The seven capabilities are implemented and tested: every statement of every spec has a test, except the six listed below.

| Capability | Open statement | Why |
|---|---|---|
| `schema` | R12.1 | the definition-as-statement feature is deferred by spec decision D3 |
| `rows` | R9.1, R9.2 | rows of temporary tables: a temporary table can be declared, but not yet filled or read |
| `recovery` | R1.9 | a database stored by an older version: this is the first version |
| `recovery` | R5.7 | a storage failure in the middle of a backup copy cannot be forced from a test |
| `sessions` | R8.3 | removal of temporary tables at close cannot be observed until `rows` R9 is closed |

Each open statement is listed in `test/<Capability>Pending.java`. These files are not part of the test run; run one directly to see its list.

Known limits:

- zdb's answers and error codes follow Derby's sources and tests, but are not yet checked against a running Derby.
- Every confirmation writes all rows of each changed table, and every question reads whole tables; zdb suits small data for now.
- The supported statements are not listed yet; the specs are the reference.
- A JDBC request that zdb has no functionality for is rejected with `SQLFeatureNotSupportedException`: stored logic, rows that step backwards, foreign keys in the description of a database.
- A whole number leaves a row as `BIGINT`, whatever the type of its column.

## Use

Put `zdb.jar` on the class path of the application. There are two ways in: JDBC, and zdb's own sessions.

### JDBC

The JDBC driver registers itself; the application needs only a connection address:

```java
try (var connection = DriverManager.getConnection("jdbc:zdb:memory:notes;create=true")) {
    try (var statement = connection.createStatement()) {
        statement.executeUpdate("CREATE TABLE NOTES (ID INT NOT NULL PRIMARY KEY, NOTE VARCHAR(200))");
    }
    try (var insert = connection.prepareStatement("INSERT INTO NOTES VALUES (?, ?)")) {
        insert.setInt(1, 1);
        insert.setString(2, "zdb runs in the application");
        insert.executeUpdate();
    }
    try (var select = connection.prepareStatement("SELECT ID, NOTE FROM NOTES WHERE ID = ?")) {
        select.setInt(1, 1);
        try (var rows = select.executeQuery()) {
            while (rows.next()) {
                IO.println(rows.getInt("ID") + " " + rows.getString("NOTE"));
            }
        }
    }
}
```

The address has Derby's shape behind zdb's own prefix:

| Address | Database |
|---|---|
| `jdbc:zdb:memory:<name>` | a database without storage under that name |
| `jdbc:zdb:<place>` | a database at that place on host storage |
| `…;create=true` | creates the database when it does not exist |

- A connection starts the database when it is not running. Without `create=true`, a database that does not exist is rejected with Derby's error `XJ004`.
- A database outlives its connections. zdb stops a database that a connection started when the application ends; a database without storage is gone then.
- Every attribute other than `create=true` is ignored, `shutdown=true`, `user` and `password` included.
- A connection takes statements with and without values, batches, statement confirmation (`setAutoCommit`, `commit`, `rollback`), savepoints and named cursors.
- `getMetaData()` describes tables, columns, primary keys, indexes and schemas.
- An error carries Derby's SQL state and text.

`zdbJdbcDemo` is a runnable script with more statements.

### Sessions

The application starts a database, opens a session on it and sends statements:

```java
var databases = new Databases();
var database = databases.startDatabase(Path.of("data")).running();
var session = Sessions.openSession(database);

Sessions.runStatement(session, "CREATE TABLE NOTES (ID INT NOT NULL PRIMARY KEY, NOTE VARCHAR(200))");
Sessions.runStatement(session, "INSERT INTO NOTES VALUES (?, ?)", 1L, "zdb runs in the application");
var answer = Sessions.runStatement(session, "SELECT ID, NOTE FROM NOTES WHERE ID = ?", 1L);
// answer.columnNames() -> [ID, NOTE], answer.rows() -> [[1, zdb runs in the application]]

Sessions.closeSession(session);
databases.stopDatabase(database);
```

`Databases` is in `airhacks.zdb.recovery.boundary`, `Sessions` in `airhacks.zdb.sessions.boundary`. A database started with a name instead of a place (`startDatabase("scratch")`) keeps nothing on storage. `zdbDemo` is a runnable script with more statements.

A connection address also reaches a database that the application started this way and has running.

## Conventions

- `version.txt` holds the version as `YYYY.MM.DD.NN` without a trailing newline; `zbump` sets it in the same commit as the change.
- A push to `main` builds the jar and publishes it as a GitHub release tagged `v<version>.<run number>`.
- A spec statement without a test is listed in a `test/<Capability>Pending.java` file, never left out silently.

## Prerequisites

Java 25+, [zb](https://github.com/AdamBien/zb), [zunit](https://github.com/AdamBien/zunit)

## Build and test

```
zb
```

`zb` compiles the sources, packages `zbo/zdb.jar`, and runs the [zunit](https://github.com/AdamBien/zunit) tests as its post-build hook.

| | |
|---|---|
| Size of `zbo/zdb.jar` | 355 kB (354,901 bytes) |
| Sources | 96 files, about 12,000 lines |
| Compile and package | under 1 second |
| Full build with the 17 test classes | about 6.5 seconds |

Measured on Linux with Java 25 and 9 cores, as the wall-clock time of `zb`.
