# zdb

A relational database that runs inside a Java application: one jar, no dependencies, no server. The application defines, changes and queries its data in a SQL subset, in isolated all-or-nothing units of work whose confirmed changes survive a crash.

The vision: an agent stores and recalls what it knows with nothing but the SQL it already knows. The SQL subset is standard SQL without zdb-specific syntax, so an agent reads the schema from the built-in tables and writes its queries on the fly.

zdb is built from specs. [Apache Derby](https://db.apache.org/derby/) is the reference for behavior: for every supported statement, zdb returns the result recorded in Derby's test outputs. Derby's ideas and code are reused where they fit a spec.

## SQL subset

A statement belongs to the subset if it is SQL:1999 or a later SQL standard, Derby's recorded test outputs hold its answer, and nothing under [Out of scope](#out-of-scope) excludes it. Conforming to a whole standard is not a goal: what Derby does not support, zdb does not support. The supported statements are not listed yet.

## Example uses

zdb serves any application that keeps its data in its own process. Three examples:

| Use | What zdb stores and answers |
|---|---|
| Agent memory | facts, decisions and notes an agent keeps across sessions; recalled with queries the agent writes itself |
| Issue trackers | issues, their states, links and history; each change is one unit of work |
| Search engines | documents and their index terms as tables; a search is a query over them |

## Capabilities

Each capability is one business component ([BCE](https://bce.design)) with its spec in the component's `package-info.java` ([sbce](https://sbce.space)). Build order is top to bottom: `schema` is first because every other capability needs a table to work on; the order is otherwise free.

| Capability | Promise |
|---|---|
| `schema` | defines tables, keys, constraints and views; answers what exists through built-in tables |
| `rows` | adds, changes and removes rows; keeps every row in line with its table's definition |
| `query` | answers a question in the SQL subset with the rows Derby gives for that statement |
| `transactions` | applies all changes of a unit of work or none; hides unfinished changes from other units of work |
| `recovery` | restores the last confirmed state from durable storage after a crash |

```mermaid
flowchart TD
    rows --> schema
    query --> schema
    rows --> transactions
    query --> transactions
    transactions --> recovery
    recovery --> storage[(host storage)]
```

An arrow reads "relies on".

## Invariants

- Every request is a statement in the SQL subset.
- Every statement in the subset is SQL:1999 or a later SQL standard, and supported by Derby; zdb adds no syntax of its own.
- No row violates a constraint its table defines.
- A confirmed change survives a crash; an unconfirmed one leaves no trace.
- Defining, changing or removing a table or view belongs to its unit of work and is undone with it.

## Out of scope

- Standard SQL that Derby does not support: conforming to a whole standard is not a goal.
- SQL without a recorded Derby answer: there is nothing to check zdb's answer against.
- SQL that belongs to no SQL standard, even where Derby supports it: an agent could not write it from what it already knows.
- Stored logic: procedures, functions and triggers are not supported; logic stays in the application.
- Remote access: the only client is the application in whose process zdb runs.
- Users and permissions: whoever runs the application may do everything.
- Derby compatibility: existing Derby databases, the DRDA protocol and Derby clients are not served. Only Derby's answers on the subset are the reference.

## Status

Inception. The capabilities above are the target; none is implemented yet. `schema` is first.

## Prerequisites

Java 25+, [zb](https://github.com/AdamBien/zb), [zunit](https://github.com/AdamBien/zunit)

## Build and test

```
zb
```

`zb` compiles the sources, packages the jar into `zbo/`, and runs the [zunit](https://github.com/AdamBien/zunit) tests; a failing test fails the build.
