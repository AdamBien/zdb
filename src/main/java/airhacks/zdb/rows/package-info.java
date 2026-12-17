/// # Rows
/// > Add, change and remove rows and keep every row in line with the definition of its table.
///
/// ## Boundary
/// - `add-rows` — add one or more rows to a table
/// - `change-rows` — give new values to the rows of a table that a condition names
/// - `remove-rows` — remove the rows of a table that a condition names
/// - `empty-table` — remove every row of a table at once
/// - `change-current-row` — give new values to the row that a cursor is on
/// - `remove-current-row` — remove the row that a cursor is on
///
/// ## Requirements
/// ### R1: Add rows
/// - R1.1 — When the application adds rows to a table, the BC shall keep every row in the unit of work.
/// - R1.2 — When the application leaves out a column with a default value, the BC shall fill the column with that default value.
/// - R1.3 — When the application leaves out a column with automatic numbering, the BC shall fill the column with its next automatic number.
/// - R1.4 — When the application gives "the default" as a value, the BC shall use the default value of the column.
/// - R1.5 — When the application gives a question in place of rows, the BC shall add every row of the answer that `query` gives.
/// - R1.6 — If the application gives a value for a column with automatic numbering, then the BC shall give the response that Derby gives for that column.
/// - R1.7 — If Derby rejects the same statement to add rows, then the BC shall reject it with the error that Derby gives.
///
/// ### R2: Keep every row in line with the definition
/// - R2.1 — If a row to add or to change has no value for a column that must have one, then the BC shall reject the statement.
/// - R2.2 — If a row to add or to change violates a primary key or a unique key, then the BC shall reject the statement.
/// - R2.3 — If a row to add or to change violates an index with the option "no two rows share these values", then the BC shall reject the statement.
/// - R2.4 — If a row to add or to change violates a foreign key, then the BC shall reject the statement.
/// - R2.5 — If a row to add or to change violates a check, then the BC shall reject the statement.
/// - R2.6 — The BC shall reject a statement that violates the definition with the error that Derby gives for that violation.
/// - R2.7 — When a value has another kind than its column and Derby converts it, the BC shall keep the value that Derby keeps.
/// - R2.8 — If a value does not fit the kind of value of its column, then the BC shall reject the statement with the error that Derby gives.
///
/// ### R3: Change rows
/// - R3.1 — When the application changes rows with a condition, the BC shall change every row that `query` names for the condition.
/// - R3.2 — When the application changes rows without a condition, the BC shall change every row of the table.
/// - R3.3 — When a new value is computed, the BC shall keep the value that `query` computes for the row.
/// - R3.4 — When the application gives "the default" as a new value, the BC shall use the default value of the column.
/// - R3.5 — If rows of another table point to a changed key, then the BC shall give the response that Derby gives.
/// - R3.6 — If Derby rejects the same statement to change rows, then the BC shall reject it with the error that Derby gives.
///
/// ### R4: Remove rows
/// - R4.1 — When the application removes rows with a condition, the BC shall remove every row that `query` names for the condition.
/// - R4.2 — When the application removes rows without a condition, the BC shall remove every row of the table.
/// - R4.3 — When the BC removes a row that other rows point to, the BC shall do to those rows what their foreign key states.
/// - R4.4 — If a foreign key that points to a row to remove forbids the removal, then the BC shall reject the statement with the error that Derby gives.
/// - R4.5 — If Derby rejects the same statement to remove rows, then the BC shall reject it with the error that Derby gives.
///
/// ### R5: Empty a table
/// - R5.1 — When the application empties a table, the BC shall remove every row of the table.
/// - R5.2 — If a foreign key of another table points to the table to empty, then the BC shall give the response that Derby gives.
/// - R5.3 — If Derby rejects the same statement to empty a table, then the BC shall reject it with the error that Derby gives.
///
/// ### R6: Change or remove the current row
/// - R6.1 — When the application changes the current row of a cursor, the BC shall change the row that the cursor is on.
/// - R6.2 — When the application removes the current row of a cursor, the BC shall remove the row that the cursor is on.
/// - R6.3 — If the cursor does not exist, is closed or is on no row, then the BC shall reject the statement with the error that Derby gives.
/// - R6.4 — If Derby rejects the same statement on the current row, then the BC shall reject it with the error that Derby gives.
///
/// ### R7: Answer a statement
/// - R7.1 — When a statement adds, changes or removes rows, the BC shall return the number of those rows.
/// - R7.2 — If no row matches the condition, then the BC shall report success with zero rows and the note that Derby gives.
/// - R7.3 — If the table of a statement does not exist, then the BC shall reject the statement with the error that Derby gives.
/// - R7.4 — If the name in a statement is a view or a built-in table, then the BC shall reject the statement with the error that Derby gives.
/// - R7.5 — When the application sends the same statement again, the BC shall treat it as a new statement.
///
/// ### R8: Rows belong to a unit of work
/// - R8.1 — When a statement changes rows, the BC shall take the writer role for its unit of work. _(why: `transactions` allows one writer at a time)_
/// - R8.2 — When the unit of work of a statement is undone, the BC shall restore every row and every emptied table to its earlier state.
/// - R8.3 — If the application stops before the unit of work of a statement finishes, then the BC shall keep no trace of the statement.
/// - R8.4 — If a statement fails after it changed rows, then the BC shall keep none of the changes of that statement.
/// - R8.5 — When the application removes a table, the BC shall remove every row of that table.
///
/// ### R9: Rows of a temporary table
/// - R9.1 — When a session ends, the BC shall remove every row of the temporary tables of that session.
/// - R9.2 — When a unit of work ends, the BC shall keep or remove the rows of a temporary table as its declaration states.
///
/// ## Entities
/// - Row
///
/// ## Decisions
/// - D1 — The BC adds rows from a question, empties a table at once, and changes or removes the row a cursor is on; it drops MERGE. _(rejected: keeping MERGE; dropping the other three)_
/// - D2 — `query` owns conditions, computed values and sub-questions; the BC relies on it. _(rejected: the BC evaluates its own, the same rules twice; simple comparisons only, without `query`)_
/// - D3 — Wherever this spec states no response, Derby's tests decide it: row counts, notes, errors and the conversion of values. _(rejected: Derby only for errors, with a success response of zdb's own)_
/// - D4 — `query` owns the cursor; the BC only changes or removes the row a named cursor is on. _(rejected: the BC opens, steps through and closes cursors itself)_
/// - D5 — Emptying a table belongs to its unit of work and is undone with it. _(rejected: emptying confirms itself and cannot be undone)_
/// - D6 — The rows of a temporary table are kept or removed at the end of a unit of work as the declaration of the table states. _(rejected: always like the rows of any other table)_
///
/// ## References
/// - [Apache Derby manuals](https://db.apache.org/derby/manuals/) — the Reference Manual's statement chapters define the statements behind every boundary operation and the answers D3 defers to
///
/// ## Out of scope
/// - Adding, changing and removing rows in one statement by comparison with a source (MERGE).
/// - Reading rows; `query` owns it.
/// - Opening, stepping through and closing a cursor; `query` owns it.
/// - Evaluating conditions and computed values; `query` owns it.
/// - Defining and changing tables, keys, constraints and indexes; `schema` owns it.
/// - The wait for the writer role, the wait limit, and undoing a statement or a unit of work; `transactions` owns them.
/// - Constraints checked only when the unit of work finishes; the BC checks every constraint at each statement.
/// - Reactions to a change (triggers); the system excludes stored logic.
package airhacks.zdb.rows;
