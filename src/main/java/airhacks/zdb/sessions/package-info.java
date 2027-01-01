/// # Sessions
/// > Give the application a session on a running database that takes every statement of the SQL subset, keeps its state between statements, and answers each statement in one shape.
///
/// ## Boundary
/// - `open-session` — open a session on a database that the application started
/// - `choose-confirmation` — switch statement confirmation on or off for the session
/// - `run-statement` — run one statement of the SQL subset, with a value for each `?` mark, and return its answer
/// - `open-cursor` — open a named cursor on a question, with a value for each `?` mark
/// - `step-cursor` — step a named cursor to its next row
/// - `close-cursor` — close a named cursor
/// - `close-session` — close the session
///
/// ## Requirements
/// ### R1: Open a session
/// - R1.1 — When the application opens a session on a running database, the BC shall return a session on that database.
/// - R1.2 — When the BC opens a session, the BC shall give it no open unit of work.
/// - R1.3 — When the BC opens a session, the BC shall switch its statement confirmation on.
/// - R1.4 — When the BC opens a session, the BC shall set its current schema to `APP`.
/// - R1.5 — If the database is not running, then the BC shall reject the request with an error of zdb that names the database.
/// - R1.6 — While several sessions are open on one database, the BC shall keep the state of each session apart from the others.
/// - R1.7 — The BC shall open a session on a running database however many sessions are open on it.
///
/// ### R2: Choose statement confirmation
/// - R2.1 — When the application switches statement confirmation off, the BC shall keep the changes of later statements unconfirmed until the application confirms them.
/// - R2.2 — When the application switches statement confirmation on, the BC shall confirm every later statement of the session by itself.
/// - R2.3 — When the application switches statement confirmation, the BC shall do for the open unit of work what `transactions` states.
///
/// ### R3: Run a statement
/// - R3.1 — When the application sends a statement, the BC shall run it in the unit of work of the session.
/// - R3.2 — When the application sends a question, the BC shall return the rows that `query` answers, with their column names.
/// - R3.3 — When a question has no rows, the BC shall return its column names and no rows.
/// - R3.4 — When the application sends a statement that adds, changes or removes rows, the BC shall return the number of those rows.
/// - R3.5 — When the application sends any other statement, the BC shall return an answer without rows and without a number of rows.
/// - R3.6 — The BC shall return with every answer the notes that Derby gives for the statement.
/// - R3.7 — When a statement has `?` marks, the BC shall use the given values in the order of the marks.
/// - R3.8 — The BC shall accept values for a question and for a statement that adds, changes or removes rows.
/// - R3.9 — When the application sends the same statement again, the BC shall run it again.
/// - R3.10 — When a statement arrives while another statement of the same session runs, the BC shall run it after the first one ends.
/// - R3.11 — The BC shall read keywords and unquoted names the same way in every locale of the application.
///
/// ### R4: Statements of the other capabilities
/// - R4.1 — When the statement defines, changes or removes a definition, the BC shall do what `schema` states for that statement.
/// - R4.2 — When the statement adds, changes or removes rows, the BC shall do what `rows` states for that statement.
/// - R4.3 — When the statement confirms or undoes the work of the session, the BC shall do what `transactions` states.
/// - R4.4 — When the statement sets, releases or undoes to a savepoint, the BC shall do what `transactions` states.
/// - R4.5 — When the statement locks a table or asks for an isolation level, the BC shall do what `transactions` states.
/// - R4.6 — When the statement changes or removes the current row of a cursor of the session, the BC shall do what `rows` states.
/// - R4.7 — When the statement declares a temporary table, the BC shall keep that table for this session only.
///
/// ### R5: Current schema
/// - R5.1 — When the application sends `SET SCHEMA`, the BC shall make that schema the current schema of the session.
/// - R5.2 — The BC shall resolve every unqualified name of a statement in the current schema of its session, whatever the kind of statement.
///
/// ### R6: Rejected statements
/// - R6.1 — If the statement text is empty, then the BC shall reject the statement with Derby's syntax error.
/// - R6.2 — If the text holds more than one statement, then the BC shall reject it with Derby's syntax error.
/// - R6.3 — If the statement is outside the SQL subset, then the BC shall reject it with the error that the capability for its kind gives.
/// - R6.4 — If the number of values differs from the number of `?` marks, then the BC shall reject the statement with Derby's error.
/// - R6.5 — If a statement fails, then the BC shall return the error that Derby gives, with its SQL state and its text.
/// - R6.6 — If a statement fails, then the BC shall keep no change of that statement.
/// - R6.7 — If a statement fails, then the BC shall leave the unit of work of the session open.
///
/// ### R7: Cursors
/// - R7.1 — When the application opens a named cursor on a question, the BC shall open it as `query` states, with the given values.
/// - R7.2 — When the application steps a cursor that has a next row, the BC shall return that row.
/// - R7.3 — When the application steps a cursor behind its last row, the BC shall answer that the cursor has no more rows.
/// - R7.4 — When the application closes a named cursor, the BC shall end that cursor.
/// - R7.5 — If a request for a cursor is invalid or fails, then the BC shall give the response that `query` states.
///
/// ### R8: Close a session
/// - R8.1 — When the application closes a session, the BC shall undo the open unit of work of that session.
/// - R8.2 — When the application closes a session, the BC shall end every cursor of that session.
/// - R8.3 — When the application closes a session, the BC shall remove every temporary table of that session with its rows.
/// - R8.4 — When the application closes a session, the BC shall report success.
/// - R8.5 — If the application closes a session that is closed, then the BC shall report success and change nothing.
/// - R8.6 — If a request other than a close arrives for a closed session, then the BC shall reject it with Derby's ended-connection error.
/// - R8.7 — If a request arrives after the stop of its database, then the BC shall reject it with Derby's ended-connection error.
/// - R8.8 — While the application neither closes a session nor stops its database, the BC shall keep the session open.
///
/// ### R9: Report statements
/// - R9.1 — When the BC has run a statement or opened a named cursor, the BC shall emit an event that names the database and the kind of the statement.
/// - R9.2 — When the BC has run a statement, the BC shall give its event the number of rows that the answer holds or that the statement added, changed or removed.
/// - R9.3 — If the BC rejects a statement, then the BC shall give its event the outcome `rejected` and the SQL state of the error.
/// - R9.4 — If the first word of a statement starts no statement of the SQL subset, then the BC shall give its event the kind `OTHER`. _(why: the first word of a wrong statement can be anything, data included)_
/// - R9.5 — The BC shall leave the text of the statement, its values and the text of its error out of the event that R9.1 states. _(why: a recording is handed around, and an application writes its data into its statements)_
///
/// ### R10: Report statement texts on request
/// - R10.1 — Where a recording asks for statement texts, when the BC has run a statement or opened a named cursor, the BC shall emit a text event that holds the statement as the application sent it.
/// - R10.2 — Where no recording asks for statement texts, the BC shall emit no text event. _(why: an application writes its data into its statements)_
/// - R10.3 — The BC shall give a text event the database, the kind, the outcome and the SQL state of its statement. _(why: a text event is read without the event that R9.1 states)_
/// - R10.4 — The BC shall leave the values for `?` marks out of a text event.
/// - R10.5 — Where a recording states a shortest duration, the BC shall emit a text event only for a statement that ran at least that long. _(why: this finds the slow statements)_
///
/// ## Entities
/// - Session, StatementEvent, StatementTextEvent
///
/// ## Decisions
/// - D1 — The session is a second way in beside the direct requests to `schema`, `rows`, `query` and `transactions`. _(rejected: the session as the only way to send a statement)_
/// - D2 — A session is opened on a started database. _(rejected: opening a session at a place or under a name starts the database, as a Derby connection does)_
/// - D3 — Every statement returns one answer shape with rows, number of rows and Derby's notes. _(rejected: rows or a number without notes; separate requests for a question and for a change)_
/// - D4 — Questions and statements that add, change or remove rows take values for `?` marks; `rows` is extended for that. _(rejected: values for questions only)_
/// - D5 — Statement confirmation is a request of its own. _(why: Derby's SQL has no statement for it and zdb adds no syntax; rejected: `AUTOCOMMIT ON` and `AUTOCOMMIT OFF` as statement text)_
/// - D6 — The session offers the named cursors of `query` beside whole answers. _(rejected: whole answers only)_
/// - D7 — Statements of one session run one after the other. _(rejected: rejection of a statement that arrives while another runs; no promise for simultaneous use)_
/// - D8 — A close undoes the open unit of work, a second close succeeds, a later request gets Derby's error for an ended connection. _(rejected: confirmation of the open work at close; rejection of a close while work is unconfirmed, as Derby does)_
/// - D9 — A session has one current schema for every kind of statement. _(rejected: only definitions follow `SET SCHEMA`)_
/// - D10 — A session never ends by itself. _(why: as a Derby connection; rejected: an end after a period without a request)_
/// - D11 — An event names the kind of a statement and never its text; its stack trace leads to the code that sent it. _(rejected: the statement text; the statement text without its values)_ — superseded by D12
/// - D12 — A second event holds the text of the statement; it is off until a recording asks for it. _(why: a slow or wrong statement is found by its text, and whoever records decides whether data may enter the recording; rejected: the text in the event that R9.1 states; a setting of zdb)_
/// - D13 — A text event keeps the values written into the statement. _(why: they often explain the statement, and a mask that misses one gives false safety; rejected: masked values)_
///
/// ## Out of scope
/// - Start, copy and stop of a database; they stay with `recovery`.
/// - A text with several statements; every request is one statement.
/// - Values for `?` marks in a statement that defines, changes or removes a definition, as in Derby.
/// - Shared state between a session and a direct request to `schema`, `rows`, `query` or `transactions`.
/// - A change to the direct requests of `schema`, `rows`, `query` and `transactions`.
/// - A limit on the number of open sessions.
/// - Remote access, users and permissions; the system excludes them.
package airhacks.zdb.sessions;
