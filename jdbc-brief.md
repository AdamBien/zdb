## Capability
- name: `jdbc`
- kind: new
- goal: the application reaches a zdb database through the standard database interface of its platform, with nothing but a connection address
- responsibility: give the application a connection for a connection address that starts the named database when needed and exposes everything zdb offers through the platform's standard database interface

## Actors
- primary: the application — opens a connection with an address, sends statements and batches, reads rows, ends its work, asks what exists, closes the connection
- supporting: `recovery` — capability `recovery`; starts the database an address names, at a place or without storage, and stops it
- supporting: `sessions` — capability `sessions`; the session behind every connection: statements, values, answers, statement confirmation, units of work, savepoints, cursors, the close
- supporting: `schema` — capability `schema`; the built-in tables that answer what exists

## Main scenario
1. `open-connection` — the application asks for a connection with a connection address, for example `jdbc:zdb:memory:sampledb;create=true`.
2. The system starts the named database when it is not running, opens a session on it, and returns a connection in the state `sessions` gives a new session.
3. `set-confirmation` — the application switches statement confirmation on or off for the connection.
4. `send-statement` — the application sends one statement of the SQL subset, with a value for each `?` mark.
5. The system runs the statement in the session of the connection and returns the answer `sessions` states: the rows with their column names for a question, the number of rows for a statement that adds, changes or removes rows, neither for any other statement, and Derby's notes in every case.
6. `read-rows` — the application steps forward through the rows of a question's answer, one row at a time; the rows come in the order and number `query` answers, without a limit; a question without rows has column names and no rows.
7. `send-batch` — the application sends several statements, or several value sets for one statement, in one request; the system runs the entries in order and returns the number of rows for each.
8. `finish-work` — the application confirms or undoes the work of the connection.
9. `use-savepoint` — the application sets, releases or undoes to a savepoint.
10. `describe-database` — the application asks what exists (tables, columns, keys, indexes); the system answers with the rows and columns Derby's tests record or expect for that request, read from the built-in tables.
11. `close-connection` — the application closes the connection.
12. The system closes the session of the connection as `sessions` states and reports success.

## Inputs
- connection address: the prefix `jdbc:zdb:`, then either `memory:` and a name for a database without storage or a place on host storage, then optional attributes, each led by `;`; required: prefix and name or place; invalid when the name or place is missing
- attribute `create=true`: optional; every other attribute is ignored
- confirmation choice: on or off; required
- statement: as `sessions` states
- values: as `sessions` states
- batch: one or more statements that are not questions, or one such statement with one or more value sets; required: at least one entry; invalid when an entry is a question
- savepoint request: set, release or undo to, with the savepoint's name; invalid as `transactions` states
- descriptive request: one of the requests the platform's interface defines for what exists; invalid when none of Derby's tests answers it

## Extensions
- 1a. the address carries another prefix -> decline it as not zdb's, without an error
- 1b. the address is malformed -> reject it with Derby's error
- 1c. the address carries an unknown attribute, `shutdown=true` included -> ignore the attribute
- 1d. the database does not exist and the address has no `create=true` -> reject the connection with Derby's "database not found" error and create nothing
- 1e. the database does not exist and the address has `create=true` -> create it, start it and connect
- 1f. the address has `create=true` and the database exists or is running -> connect to it with Derby's note that no database was created
- 1g. the database is already running -> connect to it without a new start; each connection has its own session
- 1h. `recovery` rejects the start (host storage fails, damaged data, another application has it running) -> reject the connection with the error `recovery` gives
- 4a. the statement is invalid or fails -> give the error `sessions` states, with Derby's SQL state and text
- 4b. the statement confirms or undoes work, uses a savepoint, locks a table, asks for an isolation level, or changes the current row of a cursor -> do what `sessions` states
- 7a. an entry of the batch fails -> stop at that entry and report the row counts of the entries before it together with the failure; whether the earlier entries stay follows the statement confirmation
- 7b. an entry of the batch is a question -> reject the batch
- 10a. none of Derby's tests answers the descriptive request -> reject it as not supported
- 11a. the connection is closed a second time -> report success and do nothing
- *a. the application makes a request of the platform's interface that zdb has no functionality for, such as a call to stored logic or a step backwards through rows -> reject it with the platform's "feature not supported" error; the connection stays open and its unit of work unchanged
- *b. a request other than a close arrives on a closed connection, or after the stop of its database -> reject it with Derby's error for an ended connection
- *c. the application neither closes the connection nor uses it -> the connection stays open, as its session does
- *d. the application ends -> the system stops every database a connection started; unfinished work is undone as `recovery` states

## Lifecycle
- one connection from `open-connection` until `close-connection` or the stop of its database; it keeps one session, with the state `sessions` keeps for it; the close undoes the open unit of work
- a database started by a connection runs until the application stops it through `recovery` or the application ends; closing connections never stops it

## Entities
- Connection

## Out of scope
- stopping a database through an address (`shutdown=true`) — the end of the application or `recovery` stops it
- Derby's own prefix `jdbc:derby:` — the system excludes Derby compatibility and Derby clients
- requests of the platform's interface without zdb functionality behind them: stored logic, stepping backwards through rows
- attributes other than `create=true`, users and passwords included — the system excludes users and permissions
- a change to `sessions` and `recovery` — they stay as specified; `sessions` remains zdb's own way in
- remote access — the connection lives in the application's process

## Decisions
- record: the capability is named `jdbc` after the interface it serves _(rejected: `connections`; `driver`)_
- record: a new capability on top of `sessions` and `recovery` _(rejected: extending `sessions`; replacing `sessions`)_
- record: the address prefix is `jdbc:zdb:`, with Derby's address shape after it _(rejected: `jdbc:derby:`; answering to both)_
- record: an address names a database without storage or one at a place _(rejected: databases without storage only)_
- record: opening a connection starts the database when it is not running; `sessions` D2 stays valid for sessions _(rejected: the application starts the database first)_
- record: a missing database is created only with `create=true`, otherwise rejected as Derby does; the connection is stricter than `recovery` D2 _(rejected: always create; always create a database without storage and require `create=true` only at a place)_
- record: `create=true` on an existing database connects with Derby's note _(rejected: connecting without a note; rejecting the connection)_
- record: a database started by a connection is stopped when the application ends _(rejected: `shutdown=true` as Derby; a stop when the last connection closes)_
- record: an address with another prefix is declined, a malformed one gets Derby's error, an unknown attribute is ignored _(rejected: rejecting a malformed address or unknown attribute by naming every invalid part)_
- record: the connection exposes everything zdb offers: statements and rows, units of work, description of the database, batches _(rejected: statements and rows only)_
- record: a close does what `sessions` D8 states _(rejected: rejecting a close with unconfirmed work, as Derby does)_
- record: a request without zdb functionality is rejected as not supported _(rejected: the answer Derby's driver gives)_
- record: a batch stops at its first failing entry, as Derby does _(rejected: all entries or none; continuing past a failure)_
- record: descriptive requests return Derby's answers _(rejected: only tables, columns and primary keys)_

## Open issues
- is a database that the application started through `recovery`, without a connection, also stopped when the application ends? Only databases started by a connection were answered.
- `jdbc` is not in the system brief and the system doc declares no wiring for it: may `jdbc` call `recovery`, `sessions` and `schema`?

---
Next: `/sbce new jdbc-brief.md`
