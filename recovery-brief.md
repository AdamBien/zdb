## Capability
- name: `recovery`
- kind: new
- goal: the application starts its database again after a stop or a crash and finds every confirmed change, and nothing else
- responsibility: keep every confirmed change on host storage and restore the last confirmed state when the application starts the database

## Actors
- primary: the application
- supporting: `transactions` — capability `transactions`; hands every change of a unit of work over at confirmation, leaves the unit of work unconfirmed when the changes cannot be made durable, and undoes unfinished units of work at a stop
- supporting: `schema` — capability `schema`; the definitions that are kept and restored
- supporting: `rows` — capability `rows`; the rows that are kept and restored
- supporting: host storage — external; durable storage for confirmed changes
- supporting: Apache Derby's tests — external; the error for a situation that Derby also knows

## Main scenario
1. `start-database` — the application starts a database and states the place on host storage where it is kept.
2. The system creates a new, empty database when the place holds none. Otherwise it restores the last confirmed state: every confirmed change, and no trace of a unit of work that was unfinished when the application last stopped or crashed.
3. The system returns the running database, ready for sessions, with a note that says which of these applies: the database is new, it was stopped in order before, it was recovered after a crash, or it was already running.
4. While the database runs, `transactions` hands every change of a unit of work to the system at confirmation. The system makes the changes durable on host storage, and only then is the unit of work reported as confirmed.
5. `copy-database` — the application asks for a backup copy and states the place for it; the system writes there everything confirmed at the moment of the request. Nobody waits, and unfinished units of work are left out. A backup copy is a database: the application starts it at its place like any other. There is no result beyond success. (optional)
6. `stop-database` — the application stops the database.
7. The system undoes every unfinished unit of work, ends every session and stops the database. There is no result beyond success.

## Inputs
- place of a database: a place on host storage; required for a database with storage; invalid when: the system cannot read and write there, or the place holds something that is not a database
- name of a database without storage: a name in place of a place; required for a database without storage; invalid when: empty
- place for a backup copy: a place on host storage; required; invalid when: something already exists there, or the system cannot write there
- database to copy or to stop: a database the application started; required

An invalid input is rejected with the error Derby gives for the same situation; where Derby has none, with an error of zdb's own that names the cause. A rejected request changes nothing on host storage.

## Extensions
- 1a. The application states a name in place of a place (optional) -> the system starts a database without storage: it keeps nothing on host storage and is discarded at the stop or at the end of the application.
- 1b. The same application starts a database it already has running, by place or by name -> the system returns the running database with the note "already running"; nothing is recovered again.
- 1c. Another application has the database at that place open -> rejected with Derby's error for a database that another instance already started; one application per database.
- 2a. The last write before a crash is incomplete -> the system drops it without a report; it was never reported as confirmed.
- 2b. The stored data is damaged anywhere else -> the start is rejected with an error that names the damage; nothing on host storage is changed.
- 2c. An older version of zdb stored the database -> the system starts it.
- 2d. A newer version of zdb stored the database -> the start is rejected with an error that names both versions.
- 4a. Host storage fails or is full while the system makes the changes durable -> the confirmation is rejected with an error that names the storage failure; the unit of work stays open, so the application can undo it or confirm again; the database stays usable for reading.
- 4b. The application crashes before a unit of work is reported as confirmed -> the next start shows no trace of it.
- 4c. The database has no storage -> the system reports the unit of work as confirmed at once.
- 5a. Something already exists at the place for the backup copy -> rejected; the place is left as it was.
- 5b. The database has no storage -> the copy holds its confirmed state and can be started as a database with storage.
- 6a. The database is not running: already stopped, or never started -> the stop succeeds without effect.
- 7a. A session sends a statement after its database was stopped -> rejected with the error Derby gives for a connection that no longer exists.
- *a. The application stops without a stop of the database, or crashes -> same end state as an orderly stop: every confirmed change is kept, no unfinished unit of work leaves a trace; the next start reports "recovered after a crash".

## Lifecycle
- A database with storage starts to exist at the first `start-database` for its place and is kept on host storage across stops, crashes and starts; this capability never removes it.
- A running database starts with `start-database`, is reused by every session of the application and by a repeated start, and ends with `stop-database` or with the end of the application.
- A database without storage starts with `start-database` for its name and is discarded at `stop-database` or at the end of the application.
- A backup copy starts with `copy-database` and is independent of the database it was taken from.

## Entities
- Database

## Out of scope
- removing a stored database — the application removes it from host storage itself
- encrypted storage — weighed and not offered
- a restore operation — a backup copy is started directly
- a second application that reads a database another application has open — one application per database
- delayed writing, where a confirmed change may be lost in a crash — a unit of work is confirmed only after it is durable
- salvage of a damaged database up to the first damage — the start is rejected; the application starts a backup copy
- Derby's own controls for backup, checkpoints and the log — they are stored logic, which the system excludes
- reading a database that Derby stored — the system excludes Derby compatibility
- the wait for the writer role, and the undo of a unit of work — owned by `transactions`

## Decisions
- record: a unit of work is reported as confirmed only after host storage holds its changes _(rejected: confirmation first and writing within an interval; a choice of the application between the two)_
- record: starting a database at a place that holds none creates it _(rejected: creation only on request, as Derby; a separate operation to create)_
- record: one application per database; a second application is rejected as Derby does _(rejected: an error of zdb's own; a second application that only reads)_
- record: an incomplete last write is dropped at start, any other damage rejects the start _(rejected: every unreadable part rejects the start; salvage up to the first damage)_
- record: a storage failure at confirmation rejects the confirmation and leaves the unit of work open and the database running _(rejected: undo of the unit of work at once; stop of the database)_
- record: a start returns the database with a note on how it came up _(rejected: the database only)_
- record: a stop undoes unfinished units of work _(rejected: rejection of the stop; a wait for them up to the wait limit)_
- record: errors are Derby's where Derby has one, zdb's own elsewhere _(rejected: zdb's own throughout)_
- record: a backup copy holds the confirmed state of the moment of the request and nobody waits _(rejected: the copy takes the writer role first)_
- record: a backup copy never replaces what exists at its place _(rejected: replacing it)_
- record: a backup copy is started directly as a database _(rejected: a restore operation)_
- record: a repeated start by the same application returns the running database _(rejected: rejection like a second application)_
- record: the place of a database comes with each start _(rejected: from the configuration of the application; either)_
- record: a database without storage has a name and lives until its stop _(rejected: a new one on every start)_
- record: a database without storage can be copied; the copy is the way to keep it _(rejected: rejection of the request)_
- record: a newer zdb starts a database that an older zdb stored; the reverse is rejected _(rejected: the same version only)_
- record: the capability offers a database without storage and a backup copy, and offers neither removal of a database nor encrypted storage _(rejected: offering all four; offering none)_
- record: a stop of a database that is not running succeeds without effect _(rejected: rejection)_

## Open issues
- What is left at the place of a backup copy when host storage fails, or the application stops, before the copy is complete?
