## Capability
- name: `rows`
- kind: new
- goal: the application adds, changes and removes the rows of its tables
- responsibility: add, change and remove rows and keep every row in line with its table's definition

## Actors
- primary: the application
- supporting: `schema` — capability `schema`; the definition of the table: its columns, kinds of value, default values, automatic numbering, keys, constraints and indexes
- supporting: `transactions` — capability `transactions`; the unit of work every change belongs to, the writer role, and hiding unfinished changes from other units of work
- supporting: `query` — capability `query`; which rows a condition names, computed values, the answer of a question whose rows are added, and the cursor whose current row is changed or removed
- supporting: Apache Derby's tests — external; the reference answer for every statement of this capability

## Main scenario
1. `add-rows` — the application names a table and gives one or more rows, each with a value per column; it may name only some columns.
2. The system fills each column the application left out with its default value or its next automatic number, checks every row against the table's definition and keeps the rows in the unit of work.
3. `change-rows` — the application names a table, new values for some columns and, optionally, a condition; the system changes every row the condition names, or every row of the table without a condition, and checks each changed row against the definition. (optional)
4. `remove-rows` — the application names a table and, optionally, a condition; the system removes every row the condition names, or every row of the table without a condition, and does to the rows that point to a removed row what their foreign key states. (optional)
5. `empty-table` — the application names a table; the system removes every row of it at once. (optional)
6. `change-current-row`, `remove-current-row` — the application names a cursor it opened through `query`; the system changes or removes the row that cursor is on. (optional)
7. The system returns what Derby's tests record for the statement: the number of rows added, changed or removed; when no row matches the condition, the number is zero with the note Derby gives. There is no order and no limit.

## Inputs
- rows to add: a table; optionally the columns that get a value; one or more rows of values, or a question whose answer gives the rows; a value may be "the default"; required: the table and the rows; invalid when: Derby rejects the same statement
- change: a table; one or more columns each with a new value, which may be computed or "the default"; optionally a condition; required: the table and one column with its new value; invalid when: Derby rejects the same statement
- removal: a table; optionally a condition; required: the table; invalid when: Derby rejects the same statement
- table to empty: the name of a table; required; invalid when: Derby rejects the same statement
- current-row change or removal: a table and the name of a cursor; for a change also one or more columns each with a new value; required: all; invalid when: Derby rejects the same statement

An invalid input is rejected with the error Derby's tests record for it.

## Extensions
- 1a. (optional) The rows to add are the answer of a question -> the system asks `query` and adds every row of the answer.
- 1b. The application gives a value for a column with automatic numbering -> the system responds as Derby's tests record for that column's definition.
- 2a. A row has no value for a column that must have one -> the system rejects the statement as Derby does.
- 2b. A row violates a primary key, a unique key, an index with "no two rows share these values", a foreign key or a check -> the system rejects the statement as Derby does.
- 2c. A value does not fit the column's kind of value -> the system converts or rejects it as Derby does.
- 3a. A changed key is pointed to by rows of another table -> the system responds as Derby's tests record.
- 4a. A foreign key that points to a row to remove forbids the removal -> the system rejects the statement as Derby does.
- 5a. A foreign key of another table points to the table to empty -> the system responds as Derby's tests record.
- 6a. The cursor does not exist, is closed or is on no row -> rejected as Derby does.
- 3b, 4b. No row matches the condition -> success with zero rows, as in step 7.
- *a. The table does not exist -> rejected as Derby does.
- *b. The name is a view or a built-in table -> rejected as Derby does.
- *c. A statement fails after it changed some rows -> none of its changes stay; the earlier changes of the unit of work stay. `transactions` undoes the statement.
- *d. Another unit of work holds the writer role -> the statement waits, and is rejected with Derby's lock-timeout error when the wait exceeds the wait limit. `transactions` owns both.
- *e. The same statement is sent a second time -> it is a new statement: a second `add-rows` adds the rows again unless a key rejects them as in 2b; a second `change-rows` or `remove-rows` acts on the rows that match then.
- *f. The unit of work is undone, or the application stops before it finishes -> every row added, changed or removed in it, and every table emptied in it, is as it was before.
- *g. The table is a temporary table -> its rows live for the session; at the end of a unit of work the system keeps or removes them as the table's declaration states and Derby's tests record.

## Lifecycle
- A row starts with `add-rows`, is reused by every later statement that names its table, and ends with `remove-rows`, `remove-current-row`, `empty-table`, the removal of its table, a foreign key that removes it with the row it points to, or the undoing of the unit of work that added it. A row of a temporary table also ends with the session.

## Entities
- Row

## Out of scope
- adding, changing and removing in one statement by comparison with a source (MERGE) — dropped
- reading rows — owned by `query`
- opening, stepping through and closing a cursor — owned by `query`
- evaluating conditions and computed values — owned by `query`
- defining and changing tables, keys, constraints and indexes — owned by `schema`
- waiting for the writer role, the wait limit and undoing a statement or a unit of work — owned by `transactions`
- constraints checked only when the unit of work finishes — excluded by `schema`; every constraint is checked at each change
- reactions to a change (triggers) — stored logic, excluded by the system brief

## Decisions
- record: `rows` keeps adding rows from a question, emptying a table at once and changing or removing the row a cursor is on; it drops MERGE _(rejected: keeping MERGE; dropping the other three)_
- record: `query` owns conditions, computed values and sub-questions; `rows` relies on it _(rejected: `rows` evaluates its own — the same rules twice; simple comparisons only, without `query`)_
- record: wherever this brief states no response, Derby's tests decide it: row counts, notes, errors and the conversion of values _(rejected: Derby only for errors, with a success response of zdb's own)_
- record: `query` owns the cursor; `rows` only changes or removes the row a named cursor is on _(rejected: `rows` opens, steps through and closes cursors itself)_
- record: emptying a table belongs to its unit of work and is undone with it _(rejected: emptying confirms itself and cannot be undone)_
- record: the rows of a temporary table are kept or removed at the end of a unit of work as the table's declaration states _(rejected: always like the rows of any other table)_

## Open issues
- none
