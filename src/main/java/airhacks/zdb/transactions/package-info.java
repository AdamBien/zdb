/// # Transactions
/// > Apply all changes of a unit of work or none, and hide unfinished changes from other units of work.
///
/// ## Boundary
/// - `choose-confirmation` — switch statement confirmation on or off for the session; while it is on, every statement confirms itself
/// - `set-savepoint` — name a point inside the unit of work
/// - `undo-to-savepoint` — undo the changes made since a savepoint
/// - `release-savepoint` — give up a savepoint
/// - `lock-table` — reserve a table until the unit of work ends
/// - `confirm-work` — finish the unit of work and keep its changes
/// - `undo-work` — give up the unit of work and its changes
/// - `choose-isolation` — ask for the isolation level of the session
///
/// ## Requirements
/// ### R1: A unit of work holds the changes of a session
/// - R1.1 — While a session has no open unit of work, when the application sends a statement, the BC shall start a unit of work.
/// - R1.2 — While a unit of work is open, the BC shall keep every change of its session in that unit of work.
/// - R1.3 — While a unit of work is open, the BC shall show the unit of work its own unfinished changes.
/// - R1.4 — If a statement fails, then the BC shall undo the changes of that statement only.
/// - R1.5 — If a session ends while its unit of work is open, then the BC shall undo every change of that unit of work. _(why: an application that stops ends its session)_
///
/// ### R2: Choose confirmation
/// - R2.1 — While the application has made no confirmation choice, the BC shall keep statement confirmation on. _(why: Derby's default; a forgotten confirmation loses no changes)_
/// - R2.2 — While statement confirmation is on, the BC shall confirm the unit of work after every statement.
/// - R2.3 — When the application switches statement confirmation off, the BC shall keep each unit of work open until `confirm-work` or `undo-work` ends it.
/// - R2.4 — When the application switches statement confirmation on, the BC shall confirm every later statement of the session by itself.
/// - R2.5 — If the confirmation choice is neither on nor off, then the BC shall reject the request with the error that Derby gives.
///
/// ### R3: Confirm work
/// - R3.1 — When the application confirms its unit of work, the BC shall make every change of it visible to all other units of work at once.
/// - R3.2 — When the application confirms its unit of work, the BC shall hand every change of it to `recovery` as confirmed.
/// - R3.3 — When the application confirms its unit of work, the BC shall end the unit of work.
/// - R3.4 — If `recovery` cannot make the changes durable, then the BC shall leave the unit of work unconfirmed.
/// - R3.5 — If `recovery` cannot make the changes durable, then the BC shall give the response that `recovery` states.
/// - R3.6 — If the application confirms a unit of work without changes, then the BC shall report success and change nothing.
/// - R3.7 — If the application confirms while no unit of work is open, then the BC shall report success and change nothing.
///
/// ### R4: Undo work
/// - R4.1 — When the application undoes its unit of work, the BC shall undo every change of it.
/// - R4.2 — When the application undoes its unit of work, the BC shall end the unit of work.
/// - R4.3 — If the application undoes while no unit of work is open, then the BC shall report success and change nothing.
///
/// ### R5: Savepoints
/// - R5.1 — When the application sets a savepoint with a name, the BC shall keep the savepoint in the unit of work.
/// - R5.2 — When the application undoes to a savepoint, the BC shall undo every change to rows and definitions made since that savepoint.
/// - R5.3 — When the application undoes to a savepoint, the BC shall keep every change that the unit of work made before that savepoint.
/// - R5.4 — When the application undoes to a savepoint, the BC shall end every savepoint set after it.
/// - R5.5 — When the application releases a savepoint, the BC shall end that savepoint and keep every change.
/// - R5.6 — When a unit of work ends, the BC shall end every savepoint of it.
/// - R5.7 — If no savepoint of the name to undo to or to release exists, then the BC shall reject the request with the error that Derby gives.
/// - R5.8 — If Derby rejects the same savepoint name in the same place, then the BC shall reject the request with the error that Derby gives.
///
/// ### R6: One unit of work changes data at a time
/// - R6.1 — When a unit of work makes its first change, the BC shall give it the writer role.
/// - R6.2 — While a unit of work holds the writer role, the BC shall make every other unit of work that needs the writer role wait.
/// - R6.3 — When the unit of work that holds the writer role ends, the BC shall free the writer role.
/// - R6.4 — If a unit of work waits longer than the wait limit, then the BC shall reject its statement with Derby's lock-timeout error.
/// - R6.5 — If the BC rejects a statement for the wait limit, then the BC shall keep the unit of work of that statement open. _(why: the application may retry)_
/// - R6.6 — While the application has configured no wait limit, the BC shall use a wait limit of 60 seconds.
/// - R6.7 — While the application has configured a wait limit, the BC shall use the configured wait limit.
/// - R6.8 — If the configured wait limit is not a whole number of seconds greater than 0, then the BC shall start no session.
/// - R6.9 — If the configured wait limit is not a whole number of seconds greater than 0, then the BC shall name the invalid value in the rejection.
///
/// ### R7: Questions never wait
/// - R7.1 — While another unit of work holds the writer role, the BC shall answer a question without a wait.
/// - R7.2 — The BC shall show a unit of work only the confirmed changes of other units of work.
/// - R7.3 — When another unit of work confirms between two questions of a unit of work, the BC shall show its changes to the second question.
///
/// ### R8: Lock a table
/// - R8.1 — When the application locks a table in exclusive mode, the BC shall give the writer role to its unit of work.
/// - R8.2 — When the application locks a table in share mode, the BC shall accept the request and change nothing.
/// - R8.3 — When a question marks its rows for a later change, the BC shall give the writer role to its unit of work.
/// - R8.4 — If the table to lock does not exist, then the BC shall reject the request with the error that Derby gives.
///
/// ### R9: Choose isolation
/// - R9.1 — When the application asks for the isolation level read committed, the BC shall accept the request.
/// - R9.2 — If the application asks for an isolation level other than read committed, then the BC shall reject the request as not supported. _(why: an accepted level without effect answers differently from Derby without warning)_
///
/// ### R10: Answer what is locked and what runs
/// - R10.1 — While a unit of work holds the writer role, the BC shall show one row for the writer role in Derby's built-in table for locks.
/// - R10.2 — While a unit of work holds an exclusive table lock, the BC shall show one row for that lock in Derby's built-in table for locks.
/// - R10.3 — The BC shall show no row for a share lock and no row for a lock on a row.
/// - R10.4 — While a unit of work is open, the BC shall show it in Derby's built-in table for running units of work.
///
/// ## Entities
/// - UnitOfWork, Savepoint
///
/// ## Decisions
/// - D1 — One isolation level, read committed. _(why: one level keeps zdb small; rejected: Derby's four levels, the most to build; serializable as the only level, more waiting, and Derby's tests at its default level may answer differently)_
/// - D2 — Only one unit of work changes data at a time, others wait, readers are never blocked. _(rejected: locks per row with waiting, timeout and deadlock detection as in Derby; rejecting the second writer at once)_
/// - D3 — A waiting writer is rejected after 60 seconds with Derby's lock-timeout error. _(rejected: waiting until the writer finishes, one writer that never finishes blocks all others)_
/// - D4 — A unit of work starts and ends as in Derby: every statement confirms itself unless the application switches that off. _(rejected: always explicit confirmation, which differs from Derby's default, and a forgotten confirmation loses changes)_
/// - D5 — Asking for another isolation level is rejected. _(rejected: accepting it without effect, answers would differ from Derby's without warning; no statement for it at all)_
/// - D6 — An exclusive table lock and a marking question reserve the writer role; a share lock has no effect. _(rejected: blocking readers as in Derby; dropping explicit locks)_
/// - D7 — Savepoints, explicit table locks and the built-in tables for locks and running units of work are kept. _(rejected: dropping them)_
///
/// ## References
/// - [Apache Derby manuals](https://db.apache.org/derby/manuals/) — the Reference Manual defines the statements behind every boundary operation, the lock-timeout error (governs R6.4) and the diagnostic tables for locks and transactions (governs R10)
///
/// ## Out of scope
/// - Units of work that span zdb and another system, confirmed in two phases; not reachable through statements.
/// - Isolation levels other than read committed.
/// - Several units of work that change data at the same moment, and with it lock waits per row and deadlocks.
/// - Blocking readers; a reader never waits, also not for an exclusive table lock.
/// - Making confirmed changes durable; `recovery` owns it.
/// - A statement that changes the wait limit; the application configures it before it starts zdb.
/// - Derby's tests whose expected result depends on lock waits per row, timeouts or deadlocks; they are not part of the reference.
/// - Reading the built-in tables for locks and running units of work; that is a question asked through `query`.
package airhacks.zdb.transactions;
