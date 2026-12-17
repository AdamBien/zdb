## Capability
- name: `sessions`
- kind: new
- goal: the application opens a session on a started database, sends statements to it and gets one kind of answer for each
- responsibility: give the application one session on a running database that takes every statement of the SQL subset, keeps what belongs to the session between statements, and answers each statement in one shape

## Actors
- primary: the application — opens a session, sends statements, steps through cursors, closes the session
- primary: an agent — sends the statements it writes on the fly through a session of the application
- supporting: `recovery` — capability `recovery`; the started database a session is opened on, and the end of every session when the database stops
- supporting: `transactions` — capability `transactions`; the unit of work of the session, statement confirmation, savepoints, table locks, isolation
- supporting: `schema` — capability `schema`; every statement that defines, changes or removes a definition, the current schema, the temporary tables of the session
- supporting: `rows` — capability `rows`; every statement that adds, changes or removes rows
- supporting: `query` — capability `query`; every question and the cursors of the session

## Main scenario
1. `open-session` — the application opens a session on a database that it started.
2. The system returns a session with no open unit of work, statement confirmation on, and the current schema `APP`.
3. `choose-confirmation` — the application switches statement confirmation on or off for the session.
4. `run-statement` — the application sends one statement of the SQL subset, with a value for each `?` mark of the statement.
5. The system runs the statement in the unit of work of the session, with the current schema of the session, and returns one answer. The answer holds the rows with their column names for a question, the number of rows for a statement that adds, changes or removes rows, neither for any other statement, and in every case the notes that Derby gives. The rows are in the order and number that `query` answers; a question without rows returns the column names and no rows.
6. `open-cursor` — the application opens a named cursor on a question, with a value for each `?` mark of the question.
7. `step-cursor` — the application steps the named cursor to its next row; the system returns that row, or the answer that the cursor has no more rows.
8. `close-cursor` — the application closes the named cursor.
9. `close-session` — the application closes the session.
10. The system undoes the open unit of work of the session, ends its cursors, removes its temporary tables with their rows, and reports success.

## Inputs
- database: the running database that a start of `recovery` returned; required; invalid when the database is not running
- confirmation choice: on or off; required
- statement: one statement of the SQL subset as text; required; invalid when the text is empty, holds more than one statement, or is no statement of the SQL subset
- values: one value for each `?` mark of the statement, in the order of the marks; required when the statement has marks; invalid when there are more or fewer values than marks; accepted by a question and by a statement that adds, changes or removes rows
- cursor name: the name of a cursor of the session; required; invalid as `query` states
- cursor question: one question as text, with its values; required; invalid as `query` states

## Extensions
- 1a. the database is not running -> reject the request with an error of zdb that names the database
- 4a. the text is empty or holds more than one statement -> reject the statement with Derby's syntax error
- 4b. the statement is outside the SQL subset -> reject it with the error that the capability for that kind of statement gives today
- 4c. there are more or fewer values than `?` marks -> reject the statement with the error that Derby gives
- 4d. a statement fails -> return the error that Derby gives, with its SQL state and text; keep no change of that statement; leave the unit of work open
- 4e. the statement is `SET SCHEMA` -> every later statement of the session, of every kind, resolves unqualified names in that schema
- 4f. the statement confirms or undoes the work, sets, releases or undoes to a savepoint, locks a table or asks for an isolation level -> do what `transactions` states for the session
- 4g. the statement changes or removes the row that a cursor of the session is on -> do what `rows` states for that cursor
- 4h. a second statement arrives for the same session while one runs -> run the second after the first ends
- 4i. the same statement is sent again -> run it again; the session keeps no memory of earlier statements
- 6a. `open-cursor`, `step-cursor` or `close-cursor` is invalid or fails -> give the response that `query` states
- 9a. the session is closed a second time -> report success and do nothing
- *a. a request other than `close-session` arrives after the session is closed -> reject it with Derby's error for an ended connection
- *b. the application stops the database -> the session ends as `recovery` states; every later request is rejected with Derby's error for an ended connection
- *c. several sessions are open on one database -> each has its own unit of work, statement confirmation, current schema, cursors and temporary tables; the number of sessions has no limit

## Lifecycle
- one session from `open-session` until `close-session` or the stop of its database; between statements it keeps its open unit of work, its statement confirmation, its current schema, its open cursors and its temporary tables; at its end the open unit of work is undone

## Entities
- Session

## Out of scope
- start, copy and stop of a database — they stay with `recovery`; a session is opened only on a started database
- a text with several statements — every request is one statement
- values for `?` marks in a statement that defines, changes or removes a definition — as in Derby
- shared state between a session and a direct request to `schema`, `rows`, `query` or `transactions` — the session promises its state only for requests sent through it
- a change to the direct requests of `schema`, `rows`, `query` and `transactions` — they stay as specified
- a limit on the number of open sessions
- remote access, users and permissions — excluded by the system

## Decisions
- record: the session is a second way in beside the direct requests to `schema`, `rows`, `query` and `transactions` _(rejected: the session as the only way to send a statement)_
- record: a session is opened on a started database _(rejected: opening a session at a place or under a name starts the database, as a Derby connection does)_
- record: every statement returns one answer shape with rows, row count and Derby's notes _(rejected: rows or a count without notes; rejected: separate requests for a question and for a change)_
- record: questions and statements that add, change or remove rows take values for `?` marks; `rows` is extended for that _(rejected: values for questions only)_
- record: statement confirmation is a request of its own, because Derby's SQL has no statement for it and zdb adds no syntax _(rejected: `AUTOCOMMIT ON` and `AUTOCOMMIT OFF` as statement text)_
- record: the session offers the named cursors of `query` beside whole answers _(rejected: whole answers only)_
- record: statements of one session run one after the other _(rejected: reject a statement that arrives while another runs; rejected: no promise for simultaneous use)_
- record: a close undoes the open unit of work, a second close succeeds, a later request gets Derby's error for an ended connection _(rejected: confirm the open work at close; rejected: reject a close while work is unconfirmed, as Derby does)_
- record: one current schema per session for every kind of statement _(rejected: only definitions follow `SET SCHEMA`)_

## Open issues
- does a session that the application never closes and no longer uses end by itself before the database stops? No inactivity period is stated.
- `sessions` is not in the system brief, and the system doc declares no wiring for it: may `sessions` call `schema`, `rows`, `query`, `transactions` and `recovery`?

---
Next: `/sbce new sessions-brief.md`
