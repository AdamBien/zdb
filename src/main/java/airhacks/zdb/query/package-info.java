/// # Query
/// > Answer a question in the SQL subset with the rows that Derby gives for the same statement.
///
/// ## Boundary
/// - `ask-question` — state a question and get its whole answer
/// - `open-cursor` — state a question that marks its rows for a later change, under a cursor name
/// - `step-cursor` — move a cursor to its next row
/// - `close-cursor` — end a cursor
///
/// ## Requirements
/// ### R1: Ask a question
/// - R1.1 — When the application or an agent asks a question, the BC shall return the whole answer at once.
/// - R1.2 — The BC shall give in every answer the name and the kind of value of each column.
/// - R1.3 — The BC shall return for a question the rows that Derby gives for the same statement.
/// - R1.4 — When a question asks for an order, the BC shall return the rows in that order.
/// - R1.5 — When a question skips rows, the BC shall leave out that number of rows from the start of the answer.
/// - R1.6 — When a question limits its rows, the BC shall return at most that number of rows.
/// - R1.7 — If no row matches a question, then the BC shall return the columns with zero rows.
/// - R1.8 — When the application asks the same question again, the BC shall answer it anew.
///
/// ### R2: State a question
/// - R2.1 — The BC shall accept in a question columns and computed values to select.
/// - R2.2 — The BC shall accept in a question a condition that the rows must meet.
/// - R2.3 — The BC shall accept in a question inner, left, right and cross joins of tables.
/// - R2.4 — The BC shall accept in a question groups of rows with a total for each group.
/// - R2.5 — The BC shall accept in a question a condition that the groups must meet.
/// - R2.6 — The BC shall accept in a question the removal of duplicate rows.
/// - R2.7 — The BC shall accept in a question a number for each row of the answer.
/// - R2.8 — The BC shall accept in a question the union, the difference and the intersection of two answers.
/// - R2.9 — The BC shall accept a question inside a question.
/// - R2.10 — The BC shall accept a list of values without a table as a question.
/// - R2.11 — The BC shall offer in a question every built-in function that the tests of Derby answer.
/// - R2.12 — When a question names a view, the BC shall answer in its place the question that the view stands for.
/// - R2.13 — When a question names a built-in table, the BC shall answer from the rows that the owner of that table gives.
///
/// ### R3: Give values for parameters
/// - R3.1 — When a question holds parameters, the BC shall use the given values in the order of the parameters.
/// - R3.2 — If the application gives too few, too many or unfitting values for the parameters, then the BC shall reject the question with the error that Derby gives.
///
/// ### R4: Reject a question
/// - R4.1 — If a question names a table, view, column or function that does not exist, then the BC shall reject it with the error that Derby gives.
/// - R4.2 — If a statement is not a question, then the BC shall reject it with the error that Derby gives for a statement it does not support.
/// - R4.3 — If a statement uses something outside the SQL subset, then the BC shall reject it with the error that Derby gives for a statement it does not support.
/// - R4.4 — If a computed value fails for a row, then the BC shall reject the question with the error that Derby gives.
/// - R4.5 — If a computed value fails for a row, then the BC shall return no row of the answer.
/// - R4.6 — If Derby rejects the same question, then the BC shall reject it with the error that Derby gives.
///
/// ### R5: A question belongs to a unit of work
/// - R5.1 — While another unit of work holds the writer role, the BC shall answer a question without a wait.
/// - R5.2 — The BC shall show a question only the confirmed changes of other units of work.
/// - R5.3 — The BC shall show a question the unfinished changes of its own unit of work.
/// - R5.4 — When a question marks its rows for a later change, the BC shall take the writer role for its unit of work.
///
/// ### R6: Step through a cursor
/// - R6.1 — When the application opens a cursor, the BC shall place the cursor before the first row of the answer.
/// - R6.2 — When the application opens a cursor, the BC shall take the writer role for its unit of work.
/// - R6.3 — When the application steps a cursor, the BC shall move the cursor to the next row and return that row.
/// - R6.4 — If the application steps a cursor that has no next row, then the BC shall report that there are no more rows.
/// - R6.5 — When the application closes a cursor, the BC shall end the cursor.
/// - R6.6 — When the unit of work of a cursor ends, the BC shall end the cursor. _(why: one rule in place of Derby's cursors that stay open across a confirmation)_
/// - R6.7 — When a session ends, the BC shall end every cursor of that session.
/// - R6.8 — If a cursor of the same name is open in the session, then the BC shall reject the request with the error that Derby gives.
/// - R6.9 — If no open cursor of the name to step or to close exists, then the BC shall reject the request with the error that Derby gives.
/// - R6.10 — If the wait for the writer role exceeds the wait limit, then the BC shall reject the request with Derby's lock-timeout error.
/// - R6.11 — If Derby rejects the same request to open a cursor, then the BC shall reject it with the error that Derby gives.
///
/// ### R7: Obey a hint
/// - R7.1 — When a question holds a hint that names an index, the BC shall read the table through that index.
/// - R7.2 — When a question holds a hint that fixes the join order, the BC shall join the tables in the stated order.
/// - R7.3 — The BC shall return the same rows for a question with a hint and without it.
/// - R7.4 — If a hint names an index that does not exist, then the BC shall reject the question with the error that Derby gives.
///
/// ## Entities
/// - Cursor
///
/// ## Decisions
/// - D1 — The BC keeps limiting the rows, numbering the rows, combining answers, and right and cross joins. _(rejected: dropping any of the four)_
/// - D2 — The BC offers every built-in function that Derby's tests answer. _(rejected: a core set listed by hand)_
/// - D3 — A statement may leave values open as parameters, in `query` and in `rows`. _(rejected: every value written in the statement text)_
/// - D4 — A question returns its whole answer at once; only a question that marks its rows opens a named cursor. _(rejected: every question opens a cursor; no cursor at all)_
/// - D5 — A cursor ends with its unit of work. _(rejected: as Derby, open across a confirmation and ended only by an undo)_
/// - D6 — An answer carries the name and kind of value of each column, then the rows. _(rejected: rows only; a fixed upper limit on rows that zdb enforces)_
/// - D7 — Wrong parameter values are rejected as Derby does. _(rejected: a rejection of zdb's own that names each missing, surplus or unfitting value)_
/// - D8 — The BC obeys a hint that names an index or fixes the join order. _(rejected: ignoring the hint; rejecting a question that holds one)_
/// - D9 — The BC keeps a report on how a question was run, with the steps zdb took: tables read, index used, join order, rows per step. _(why: Derby's report describes Derby's own storage; rejected: no report; Derby's text where it applies)_
/// - D10 — How the application asks for the report of D9 is open; this spec holds no operation and no statement for it yet. _(rejected for now: an operation of the BC; Derby's two built-in calls)_
///
/// ## References
/// - [Apache Derby manuals](https://db.apache.org/derby/manuals/) — the Reference Manual defines the questions, built-in functions and hints that this BC answers (governs R1.3, R2, R7); its error chapter defines the rejections of R4
///
/// ## Out of scope
/// - Changing rows; `rows` owns it, a question only reads.
/// - Defining tables and views; `schema` owns it.
/// - A cursor that stays open across the end of its unit of work.
/// - A cursor for a question that does not mark its rows; the whole answer comes at once.
/// - A fixed upper limit on the rows of an answer; an answer is limited only when the question limits it.
/// - Questions over rows that stored logic produces; the system excludes stored logic.
/// - SQL that Derby does not support, and SQL that none of the tests of Derby answers.
package airhacks.zdb.query;
