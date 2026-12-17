## Capability
- name: `query`
- kind: new
- goal: the application or an agent asks a question in the SQL subset and gets the answer Derby gives
- responsibility: answer a question in the SQL subset with the rows Derby gives for the same statement

## Actors
- primary: the application
- primary: an agent
- supporting: `schema` — capability `schema`; what exists: tables, columns, views with the question each stands for, synonyms and the built-in tables
- supporting: `rows` — capability `rows`; the rows of the tables a question reads
- supporting: `transactions` — capability `transactions`; the unit of work a question belongs to, seeing only confirmed changes of other units of work, and the writer role a marking question takes
- supporting: Apache Derby's tests — external; the reference answer for every statement of this capability

## Main scenario
1. `ask-question` — the application or an agent states a question in the SQL subset, with one value for each parameter the question leaves open.
2. The system reads the tables, views and built-in tables the question names, as the unit of work sees them, and computes the answer.
3. The system returns the whole answer at once: for each column its name and kind of value, then the rows. The rows are in a stated order only when the question asks for one. There is no limit unless the question sets one. When nothing matches, the answer is the columns with zero rows.
4. `open-cursor` — the application states a question that marks its rows for a later change and gives the cursor a name; the system takes the writer role for the unit of work and places the cursor before the first row. (optional)
5. `step-cursor` — the application moves the named cursor to the next row; the system returns that row, or reports that there are no more rows. (optional)
6. The application changes or removes the row the cursor is on through `rows`. (optional)
7. `close-cursor` — the application closes the named cursor. (optional)

## Inputs
- question: a statement in the SQL subset that reads and does not change; it may select columns and computed values, name tables, views and built-in tables, join them (inner, left, right, cross), state a condition, group rows and compute totals, filter groups, remove duplicates, order the rows, skip rows and limit their number, number the rows, combine answers (union, except, intersect), hold sub-questions, and use every built-in function that Derby's tests answer; it may be a list of values without a table; it may leave values open as parameters; required: the statement; invalid when: Derby rejects the same statement
- parameter values: one value for each parameter of the statement, in order; required: one per parameter; invalid when: Derby rejects the same values
- cursor to open: a name and a question that marks its rows for a later change; required: both; invalid when: Derby rejects the same request
- cursor to step or close: the name of a cursor; required; invalid when: no open cursor of that name exists

An invalid input is rejected with the error Derby's tests record for it.

## Extensions
- 1a. The question names a table, view, column or function that does not exist -> rejected as Derby does.
- 1b. The statement is not a question, or uses something outside the SQL subset -> rejected as Derby does for a statement it does not support.
- 1c. The application gives too few, too many or unfitting parameter values -> rejected as Derby does.
- 1d. The same question is asked a second time -> it is answered anew; the answer may show changes that other units of work confirmed in between.
- 1e. The question marks its rows for a later change but opens no cursor -> the system takes the writer role for the unit of work and returns the whole answer.
- 2a. Another unit of work is changing data -> the question does not wait and sees only confirmed changes. `transactions` owns this.
- 2b. The unit of work of the question changed data itself -> the answer shows its own unfinished changes.
- 2c. A computed value fails for a row, for example a division by zero or a value that cannot be converted -> the system rejects the question as Derby does; no partial answer.
- 2d. The question names a view -> the system answers the question the view stands for in its place.
- 4a. Another unit of work holds the writer role -> the request waits, and is rejected with Derby's lock-timeout error when the wait exceeds the wait limit. `transactions` owns both.
- 4b. A cursor of that name is already open in the session -> rejected as Derby does.
- 4c. Every statement confirms itself -> the unit of work ends with the request and the cursor with it; a cursor is of use only while the application has switched that off.
- 5a. The cursor is already past the last row -> the system reports again that there are no more rows.
- 5b, 7a. No open cursor of that name exists -> rejected as Derby does.
- *a. The unit of work is confirmed or undone -> every cursor opened in it ends.
- *b. The session ends, or the application stops -> every cursor of the session ends.

## Lifecycle
- A cursor starts with `open-cursor`, is reused by `step-cursor` and by the statements of `rows` that name it, and ends with `close-cursor`, with the end of its unit of work, or with the session. The writer role it took ends with the unit of work.
- A question asked with `ask-question` keeps nothing after its answer.

## Entities
- Cursor

## Out of scope
- changing rows — owned by `rows`; a question only reads
- defining tables and views — owned by `schema`
- keeping a cursor open across the end of its unit of work — dropped for the simpler rule
- a cursor for a question that does not mark its rows — the whole answer comes at once
- a fixed upper limit on the rows of an answer — an answer is limited only when the question limits it
- questions over rows produced by stored logic — stored logic is excluded by the system brief
- SQL that Derby does not support, and SQL that none of Derby's tests answers — excluded by the system brief

## Decisions
- record: `query` keeps limiting the rows, numbering the rows, combining answers, and right and cross joins _(rejected: dropping any of the four)_
- record: `query` offers every built-in function that Derby's tests answer _(rejected: a core set listed by hand)_
- record: a statement may leave values open as parameters, in `query` and in `rows` _(rejected: every value written in the statement text)_
- record: a question returns its whole answer at once; only a question that marks its rows opens a named cursor _(rejected: every question opens a cursor; no cursor at all)_
- record: a cursor ends with its unit of work _(rejected: as Derby, open across a confirmation and ended only by an undo)_
- record: an answer carries the name and kind of value of each column, then the rows _(rejected: rows only; a fixed upper limit on rows that zdb enforces)_
- record: wrong parameter values are rejected as Derby does _(rejected: a rejection of zdb's own that names each missing, surplus or unfitting value)_

## Open issues
- which further Derby features does `query` drop: reports on how a question was run (plans, runtime statistics), and comments that force an index or join order?
