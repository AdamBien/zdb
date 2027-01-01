/// # Recovery
/// > Keep every confirmed change on host storage and restore the last confirmed state when the application starts the database.
///
/// ## Boundary
/// - `start-database` — start the database at a place on host storage, or a database without storage under a name
/// - `copy-database` — write a backup copy of a running database to another place
/// - `stop-database` — stop a running database
///
/// ## Requirements
/// ### R1: Start a database
/// - R1.1 — When the application starts a database at a place that holds none, the BC shall create a new, empty database there.
/// - R1.2 — When the application starts a database at a place that holds one, the BC shall restore the last confirmed state of that database.
/// - R1.3 — When a start succeeds, the BC shall return the running database, ready for sessions.
/// - R1.4 — When a start creates a database, the BC shall return the note "new".
/// - R1.5 — When the application starts a database that it stopped before, the BC shall return the note "stopped in order".
/// - R1.6 — When the application starts a database that it did not stop before, the BC shall return the note "recovered after a crash".
/// - R1.7 — When the application starts a database that it already has running, the BC shall return the running database with the note "already running".
/// - R1.8 — When the application starts a database that it already has running, the BC shall restore nothing again.
/// - R1.9 — When the application starts a database that an older version of zdb stored, the BC shall start it.
///
/// ### R2: Restore the last confirmed state
/// - R2.1 — The BC shall show after a start every change that the BC reported as confirmed before.
/// - R2.2 — The BC shall show after a start no trace of a unit of work that was unfinished at the last stop or crash.
/// - R2.3 — When the application ends without a stop of the database, the BC shall restore at the next start the state that a stop leaves.
/// - R2.4 — If the last write before a crash is incomplete, then the BC shall drop that write at the start without a report. _(why: the BC never reported it as confirmed)_
///
/// ### R3: Make confirmed changes durable
/// - R3.1 — When `transactions` hands over the changes of a unit of work, the BC shall make them durable on host storage.
/// - R3.2 — The BC shall report a unit of work as confirmed only after host storage holds its changes.
/// - R3.3 — If host storage fails or is full during a confirmation, then the BC shall reject the confirmation with an error that names the storage failure.
/// - R3.4 — If the BC rejects a confirmation, then the BC shall leave the unit of work open.
/// - R3.5 — If the BC rejects a confirmation, then the BC shall keep the database running.
///
/// ### R4: Run a database without storage
/// - R4.1 — When the application starts a database under a name without a place, the BC shall start a database that keeps nothing on host storage.
/// - R4.2 — While a database has no storage, the BC shall report a unit of work as confirmed at once.
/// - R4.3 — When the application stops a database without storage, the BC shall discard it.
/// - R4.4 — When the application starts a database without storage under the name of a discarded one, the BC shall start a new, empty database.
///
/// ### R5: Copy a database
/// - R5.1 — When the application asks for a backup copy, the BC shall write to the stated place every change confirmed at the moment of the request.
/// - R5.2 — The BC shall leave out of a backup copy the changes of every unfinished unit of work.
/// - R5.3 — While a unit of work holds the writer role, the BC shall write a backup copy without a wait.
/// - R5.4 — When the application starts a database at the place of a backup copy, the BC shall start the copy as a database of its own.
/// - R5.5 — When the application copies a database without storage, the BC shall write a copy that starts as a database with storage.
/// - R5.6 — If something exists at the place for a backup copy, then the BC shall reject the request and leave the place as it was.
/// - R5.7 — If host storage fails while the BC writes a backup copy, then the BC shall reject the request and remove what it wrote.
/// - R5.8 — If the application starts a database at the place of an incomplete backup copy, then the BC shall reject the start as damaged data.
///
/// ### R6: Stop a database
/// - R6.1 — When the application stops a database, the BC shall undo every unfinished unit of work through `transactions`.
/// - R6.2 — When the application stops a database, the BC shall end every session of that database.
/// - R6.3 — When the application stops a database that is not running, the BC shall report success without effect.
/// - R6.4 — If a session sends a statement after the stop of its database, then the BC shall reject it with Derby's error for an ended connection.
///
/// ### R7: Reject a request
/// - R7.1 — If another application has the database at the stated place running, then the BC shall reject the start with the error that Derby gives.
/// - R7.2 — If the stored data is damaged outside an incomplete last write, then the BC shall reject the start with an error that names the damage.
/// - R7.3 — If a newer version of zdb stored the database, then the BC shall reject the start with an error that names both versions.
/// - R7.4 — If the BC cannot read and write at the stated place, then the BC shall reject the request.
/// - R7.5 — If the stated place holds something that is not a database, then the BC shall reject the start.
/// - R7.6 — If the name of a database without storage is empty, then the BC shall reject the start.
/// - R7.7 — If Derby has an error for the cause of a rejection, then the BC shall reject the request with that error.
/// - R7.8 — If Derby has no error for the cause of a rejection, then the BC shall reject the request with an error that names the cause.
/// - R7.9 — If the BC rejects a request, then the BC shall change nothing on host storage.
///
/// ### R8: Report the work on host storage
/// - R8.1 — When the BC has written the changes of a unit of work to host storage, the BC shall emit an event that names the database and the number of bytes written.
/// - R8.2 — If host storage fails during a confirmation, then the BC shall give its event the outcome `failed`.
/// - R8.3 — When the BC has started a database with storage, the BC shall emit an event that names the database, the note of the start, and the number of entries and bytes read.
/// - R8.4 — If the BC rejects the start of a database with storage, then the BC shall give its event the outcome `rejected` and the SQL state of the error.
/// - R8.5 — The BC shall emit no confirmation or start event for a database without storage, for a unit of work without changes, or for a database that already runs. _(why: none of them works on host storage)_
///
/// ### R9: Report what a running database holds
/// - R9.1 — While a database runs, with or without storage, the BC shall emit in each period of a recording an event that names the database, the number of its confirmed tables and the number of confirmed rows it holds in memory.
/// - R9.2 — While units of work are open, the BC shall name in that event their number, the age of the oldest one and the number of changes they can still undo.
/// - R9.3 — When the application stops a database, the BC shall emit no further usage event for it.
///
/// ## Entities
/// - Database, ConfirmationEvent, StartEvent, UsageEvent
///
/// ## Decisions
/// - D1 — A unit of work is reported as confirmed only after host storage holds its changes. _(rejected: confirmation first and writing within an interval; a choice of the application between the two)_
/// - D2 — Starting a database at a place that holds none creates it. _(rejected: creation only on request, as Derby; a separate operation to create)_
/// - D3 — One application per database; a second application is rejected as Derby does. _(rejected: an error of zdb's own; a second application that only reads)_
/// - D4 — An incomplete last write is dropped at start, any other damage rejects the start. _(rejected: every unreadable part rejects the start; salvage up to the first damage)_
/// - D5 — A storage failure at confirmation rejects the confirmation and leaves the unit of work open and the database running. _(rejected: undo of the unit of work at once; stop of the database)_
/// - D6 — A start returns the database with a note on how it came up. _(rejected: the database only)_
/// - D7 — A stop undoes unfinished units of work. _(rejected: rejection of the stop; a wait for them up to the wait limit)_
/// - D8 — Errors are Derby's where Derby has one, zdb's own elsewhere. _(rejected: zdb's own throughout)_
/// - D9 — A backup copy holds the confirmed state of the moment of the request and nobody waits. _(rejected: the copy takes the writer role first)_
/// - D10 — A backup copy never replaces what exists at its place. _(rejected: replacing it)_
/// - D11 — A backup copy is started directly as a database. _(rejected: a restore operation)_
/// - D12 — A repeated start by the same application returns the running database. _(rejected: rejection like a second application)_
/// - D13 — The place of a database comes with each start. _(rejected: from the configuration of the application; either)_
/// - D14 — A database without storage has a name and lives until its stop. _(rejected: a new one on every start)_
/// - D15 — A database without storage can be copied; the copy is the way to keep it. _(rejected: rejection of the request)_
/// - D16 — A newer zdb starts a database that an older zdb stored; the reverse is rejected. _(rejected: the same version only)_
/// - D17 — The BC offers a database without storage and a backup copy, and offers neither removal of a database nor encrypted storage. _(rejected: offering all four; offering none)_
/// - D18 — A stop of a database that is not running succeeds without effect. _(rejected: rejection)_
/// - D19 — A failed backup copy leaves nothing usable: the BC removes what it wrote, and never starts a partial copy. _(rejected: the copy appears only when complete; the partial copy stays for the application to remove)_
/// - D20 — The event of a confirmation carries the number of bytes written. _(why: a confirmation writes every row of each changed table, so its cost grows with the table and not with the change)_
/// - D21 — The usage event counts tables, rows and unfinished work, and states no bytes. _(why: the platform records the heap; the counts tell which database fills it; rejected: an estimate of the bytes)_
///
/// ## References
/// - [Apache Derby manuals](https://db.apache.org/derby/manuals/) — the Reference Manual's error chapter defines the errors that R6.4, R7.1 and R7.7 defer to
///
/// ## Out of scope
/// - Removing a stored database; the application removes it from host storage itself.
/// - Encrypted storage.
/// - A restore operation; the application starts a backup copy directly.
/// - A second application that reads a database another application has running.
/// - Delayed writing, where a crash may lose a confirmed change.
/// - Salvage of a damaged database up to the first damage; the application starts a backup copy.
/// - Derby's own controls for backup, checkpoints and the log; the system excludes stored logic.
/// - Reading a database that Derby stored; the system excludes Derby compatibility.
/// - The wait for the writer role and the undo of a unit of work; `transactions` owns them.
package airhacks.zdb.recovery;
