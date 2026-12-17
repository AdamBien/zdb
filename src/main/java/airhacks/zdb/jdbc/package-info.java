/// # Jdbc
/// > Give the application a connection for a connection address that starts the named database when needed and exposes everything zdb offers through the standard database interface of the platform.
///
/// ## Boundary
/// - `open-connection` — open a connection to the database that a connection address names
/// - `set-confirmation` — switch statement confirmation on or off for the connection
/// - `send-statement` — run one statement of the SQL subset, with a value for each `?` mark, and return its answer
/// - `read-rows` — step forward through the rows of the answer to a question
/// - `send-batch` — run several statements, or one statement with several value sets, in one request
/// - `finish-work` — confirm or undo the work of the connection
/// - `use-savepoint` — set, release or undo to a savepoint
/// - `describe-database` — answer what exists in the database
/// - `close-connection` — close the connection
///
/// ## Requirements
/// ### R1: Open a connection
/// - R1.1 — When the application opens a connection to a database that is not running, the BC shall start that database through `recovery`.
/// - R1.2 — When the application opens a connection, the BC shall open one session on the named database for that connection.
/// - R1.3 — When the BC opens a connection, the BC shall return it in the state that `sessions` gives a new session.
/// - R1.4 — When the address names a running database, the BC shall connect to it without a new start.
/// - R1.5 — While several connections are open on one database, the BC shall give each connection a session of its own.
/// - R1.6 — When the address has `create=true` and the database does not exist, the BC shall create the database, start it and connect.
/// - R1.7 — When the address has `create=true` and the database exists or runs, the BC shall connect to it.
/// - R1.8 — When the address has `create=true` and the database exists or runs, the BC shall add Derby's note that no database was created.
/// - R1.9 — If the database does not exist and the address has no `create=true`, then the BC shall reject the connection with Derby's "database not found" error.
/// - R1.10 — If the BC rejects a connection for a database that does not exist, then the BC shall create nothing.
/// - R1.11 — If `recovery` rejects the start of the database, then the BC shall reject the connection with the error that `recovery` gives.
///
/// ### R2: Connection address
/// - R2.1 — When the address is `jdbc:zdb:memory:` with a name, the BC shall address the database without storage of that name.
/// - R2.2 — When the address is `jdbc:zdb:` with a place on host storage, the BC shall address the database at that place.
/// - R2.3 — The BC shall read every part of the address after a `;` as an attribute.
/// - R2.4 — If the address has another prefix than `jdbc:zdb:`, then the BC shall decline it as not zdb's, without an error.
/// - R2.5 — If the address has the prefix `jdbc:zdb:` and no name or place, then the BC shall reject it with Derby's error.
/// - R2.6 — If the address has an attribute other than `create=true`, then the BC shall ignore that attribute.
/// - R2.7 — If the address has `shutdown=true`, then the BC shall leave the database running.
///
/// ### R3: Set statement confirmation
/// - R3.1 — When the application switches statement confirmation on or off, the BC shall do what `sessions` states for the session of the connection.
///
/// ### R4: Send a statement
/// - R4.1 — When the application sends a statement, the BC shall run it in the session of the connection with the given values.
/// - R4.2 — When the application sends a statement, the BC shall return the answer that `sessions` states for it.
/// - R4.3 — The BC shall give with every answer the notes that Derby gives for the statement.
/// - R4.4 — If the statement is invalid or fails, then the BC shall give the error that `sessions` states, with Derby's SQL state and text.
/// - R4.5 — When the statement confirms or undoes work, uses a savepoint, locks a table or asks for an isolation level, the BC shall do what `sessions` states.
/// - R4.6 — When the statement changes or removes the current row of a cursor of the connection, the BC shall do what `sessions` states.
///
/// ### R5: Read rows
/// - R5.1 — When the application steps through the answer to a question, the BC shall return the next row.
/// - R5.2 — The BC shall return the rows of an answer in the order and number that `query` answers, without a limit.
/// - R5.3 — When the application steps behind the last row, the BC shall answer that the answer has no more rows.
/// - R5.4 — When a question has no rows, the BC shall return its column names and no rows.
///
/// ### R6: Send a batch
/// - R6.1 — When the application sends a batch of statements, the BC shall run them in the order of the batch.
/// - R6.2 — When the application sends one statement with several value sets, the BC shall run the statement once for each value set, in their order.
/// - R6.3 — When every entry of a batch succeeds, the BC shall return the number of rows of each entry.
/// - R6.4 — If an entry of a batch fails, then the BC shall run no later entry.
/// - R6.5 — If an entry of a batch fails, then the BC shall report the failure with the number of rows of each earlier entry.
/// - R6.6 — While statement confirmation is on, if an entry of a batch fails, then the BC shall keep the changes of the earlier entries.
/// - R6.7 — While statement confirmation is off, if an entry of a batch fails, then the BC shall leave the changes of the earlier entries unconfirmed.
/// - R6.8 — If an entry of a batch is a question, then the BC shall reject the batch.
/// - R6.9 — If a batch has no entry, then the BC shall reject the batch.
///
/// ### R7: Finish work
/// - R7.1 — When the application confirms the work of the connection, the BC shall confirm the unit of work of its session as `sessions` states.
/// - R7.2 — When the application undoes the work of the connection, the BC shall undo the unit of work of its session as `sessions` states.
///
/// ### R8: Use a savepoint
/// - R8.1 — When the application sets a savepoint, the BC shall do what `transactions` states for the session of the connection.
/// - R8.2 — When the application releases a savepoint, the BC shall do what `transactions` states.
/// - R8.3 — When the application undoes to a savepoint, the BC shall do what `transactions` states.
/// - R8.4 — If a savepoint request is invalid, then the BC shall give the error that `transactions` states.
///
/// ### R9: Describe the database
/// - R9.1 — When the application asks what exists, the BC shall answer with the rows and columns that Derby's tests record or expect for that request.
/// - R9.2 — The BC shall read every such answer from the built-in tables of `schema`.
/// - R9.3 — If none of Derby's tests answers the request, then the BC shall reject it as not supported.
///
/// ### R10: Close a connection
/// - R10.1 — When the application closes a connection, the BC shall close its session as `sessions` states.
/// - R10.2 — When the application closes a connection, the BC shall report success.
/// - R10.3 — If the application closes a connection that is closed, then the BC shall report success and change nothing.
/// - R10.4 — If a request other than a close arrives on a closed connection, then the BC shall reject it with Derby's ended-connection error.
/// - R10.5 — If a request arrives after the stop of the database of the connection, then the BC shall reject it with Derby's ended-connection error.
/// - R10.6 — While the application neither closes a connection nor stops its database, the BC shall keep the connection open.
/// - R10.7 — When the application closes the last connection of a database, the BC shall leave the database running.
///
/// ### R11: Requests without zdb functionality
/// - R11.1 — If the application makes a request of the platform's interface that zdb has no functionality for, then the BC shall reject it with the platform's "feature not supported" error.
/// - R11.2 — If the BC rejects a request as not supported, then the BC shall keep the connection open.
/// - R11.3 — If the BC rejects a request as not supported, then the BC shall leave the unit of work of the connection unchanged.
///
/// ### R12: End of the application
/// - R12.1 — When the application ends, the BC shall stop through `recovery` every database that a connection started.
/// - R12.2 — When the application ends, the BC shall leave alone every database that the application started through `recovery` itself.
///
/// ## Entities
/// - Connection
///
/// ## Decisions
/// - D1 — The capability is named `jdbc` after the interface it serves. _(why: it is the name a Java developer looks for, and it appears in the driver class name that applications configure, beside the `jdbc:zdb:` prefix; rejected: `connections`, which is also too close to `sessions`; `driver`)_
/// - D2 — `jdbc` is a capability of its own on top of `sessions` and `recovery`. _(rejected: an extension of `sessions`; a replacement of `sessions`)_
/// - D3 — The address prefix is `jdbc:zdb:`, with Derby's address shape after it. _(rejected: `jdbc:derby:`; both prefixes)_
/// - D4 — An address names a database without storage or a database at a place. _(rejected: databases without storage only)_
/// - D5 — A connection starts the database when it is not running; D2 of `sessions` stays valid for sessions. _(rejected: a start by the application first)_
/// - D6 — A missing database is created only with `create=true`, else rejected as Derby does; the connection is stricter than D2 of `recovery`. _(rejected: creation in every case; `create=true` required only at a place)_
/// - D7 — `create=true` on an existing database connects with Derby's note. _(rejected: a connection without a note; rejection of the connection)_
/// - D8 — A database that a connection started is stopped when the application ends. _(rejected: `shutdown=true` as Derby; a stop when the last connection closes)_
/// - D9 — An address with another prefix is declined, a malformed one gets Derby's error, an unknown attribute is ignored. _(rejected: rejection that names every invalid part)_
/// - D10 — The connection exposes everything zdb offers: statements and rows, units of work, description of the database, batches. _(rejected: statements and rows only)_
/// - D11 — A close does what D8 of `sessions` states. _(rejected: rejection of a close with unconfirmed work, as Derby does)_
/// - D12 — A request without zdb functionality is rejected as not supported. _(rejected: the answer that Derby's driver gives)_
/// - D13 — A batch stops at its first failed entry, as Derby does. _(rejected: all entries or none; continuation past a failure)_
/// - D14 — Descriptive requests return Derby's answers. _(rejected: tables, columns and primary keys only)_
/// - D15 — Only a database that a connection started is stopped at the end of the application; `recovery` stays unchanged. _(rejected: a stop of every running database)_
///
/// ## References
/// - [JSR 221 — JDBC 4.x API Specification](https://jcp.org/en/jsr/detail?id=221) — the standard database interface of the platform: its requests, the declined address (R2.4) and the "feature not supported" error (R11)
/// - [Apache Derby manuals](https://db.apache.org/derby/manuals/) — the address shape (R2), the errors and notes that R1.8, R1.9, R2.5, R10.4 and R10.5 defer to
///
/// ## Out of scope
/// - A stop of a database through an address (`shutdown=true`); the end of the application or `recovery` stops it.
/// - Derby's own prefix `jdbc:derby:`; the system excludes Derby compatibility.
/// - Requests of the platform's interface without zdb functionality: stored logic, steps backwards through rows.
/// - Attributes other than `create=true`, users and passwords included; the system excludes users and permissions.
/// - A change to `sessions` and `recovery`; `sessions` stays zdb's own way in.
/// - Remote access; the connection lives in the process of the application.
package airhacks.zdb.jdbc;
