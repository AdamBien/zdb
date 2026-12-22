## Capability
- name: `schema`
- kind: new
- goal: the application defines its tables, keys, constraints, indexes and views, and the application or an agent learns what exists
- responsibility: keep every definition the application makes and answer what exists and how it is defined through built-in tables

## Actors
- primary: the application
- primary: an agent
- supporting: `transactions` — capability `transactions`; the unit of work a definition belongs to and is undone with
- supporting: Apache Derby's tests — external; the reference answer for every statement of this capability, the built-in tables included

## Main scenario
1. `defineTable` — the application names a table and states its columns, keys and constraints.
2. The system keeps the definition and shows the table, its columns, keys and constraints in the built-in tables.
3. `defineIndex` — the application names an index over columns of a table. (optional)
4. `defineView` — the application names a view and the question it stands for. (optional)
5. `changeTable` — the application adds a column, adds or removes a key or constraint, or changes a column of a table. (optional)
6. The application or an agent reads the built-in tables. This is a question asked through `query`; `schema` has no operation for it.
7. The system answers with the tables, columns, keys, constraints, indexes and views that exist, with the same built-in tables, columns and rows as Derby gives for the same definitions; when the application has defined nothing, the built-in tables still list themselves.
8. `removeTable`, `removeIndex`, `removeView` — the application removes what it defined; the system removes it from the built-in tables. (optional)

Further operations, each optional and each with its counterpart for removal: `renameTable`, `renameColumn`, `renameIndex`; `defineSequence`, `removeSequence`; `defineSynonym`, `removeSynonym`; `declareTemporaryTable`.

## Inputs
- table definition: a name; one or more columns, each with a name, a kind of value, and optionally "must have a value", a default value, automatic numbering; optionally a primary key, unique keys, foreign keys each with what happens when the row it points to is removed, and checks; required: the name and one column with name and kind of value; invalid when: Derby rejects the same definition
- kind of value: one of whole numbers, decimal numbers, floating-point numbers, text of fixed or limited length, date, time, timestamp, true/false, large text, large binary; invalid when: any other kind
- index definition: a name, a table, one or more of its columns, optionally "no two rows share these values"; required: all but the option; invalid when: Derby rejects the same definition
- view definition: a name and a question in the SQL subset; required: both; invalid when: Derby rejects the same definition
- table change: the table and one change — a column to add, a key or constraint to add or remove, a column to alter; required: both; invalid when: Derby rejects the same change
- name to remove or rename: the name of a table, index, view, sequence or synonym; for a rename also the new name; required: all; invalid when: Derby rejects the same request

An invalid input is rejected with the error Derby's tests record for it.

## Extensions
- 1a. A table, view or synonym of that name already exists -> the system rejects the definition as Derby does; nothing changes.
- 1b. A foreign key points to a table or key that does not exist -> rejected as Derby does.
- 3a. The table or a column of the index does not exist -> rejected as Derby does.
- 4a. The view's question names something that does not exist -> rejected as Derby does.
- 5a. Existing rows violate the key or constraint to add -> the system rejects the change; the table stays as it was.
- 8a. The name to remove does not exist -> rejected as Derby does.
- 8b. A view or a foreign key of another table relies on the table to remove -> the system responds as Derby's tests record.
- *a. The same definition is requested a second time -> rejected as in 1a; a repeated removal as in 8a.
- *b. The unit of work a definition, change or removal belongs to is undone, or the application stops before finishing it -> the definition, change or removal leaves no trace, in the tables and in the built-in tables.
- *c. (optional) The application obtains the defining statement of a table, index or view, as Derby's separate tool produces it. Not built now; the place to extend later.

## Lifecycle
- A definition starts with its `define…` operation, is reused by every later statement that names it, and ends with its `remove…` operation or when the unit of work that made it is undone. A temporary table ends with the application's session.

## Entities
- Table
- Column
- Key
- Constraint
- Index
- View
- Sequence
- Synonym

## Out of scope
- named groups of tables (defining, removing or switching between them) — dropped to keep zdb small
- constraints checked only when the unit of work finishes — dropped; every constraint is checked at each change
- XML values and user-defined kinds of value — dropped; user-defined kinds are stored logic by another name
- the SQL standard's own catalog — Derby does not have it
- stored logic, users and permissions — excluded by the system brief

## Decisions
- record: the built-in tables are Derby's own, with the same names, columns and rows _(rejected: the SQL standard's catalog — Derby's tests hold no answer for it; rejected: both — twice the catalog)_
- record: reading the built-in tables is a question asked through `query` _(rejected: an inspection operation of `schema`'s own — it would be syntax Derby does not have)_
- record: the definition as a statement is optional and built later, from what Derby's separate tool offers _(rejected: a zdb statement for it now)_
- record: sequences, synonyms, temporary tables, automatic numbering and renaming are kept _(rejected: dropping them with named groups and deferred checks)_
- record: columns hold numbers, text, date, time, timestamp, true/false, large text and large binary _(rejected: these without the large kinds; rejected: everything Derby has)_
- record: wherever this brief does not state a response, Derby's tests decide it _(rejected: specifying each response by hand)_

## Open issues
- Derby addresses its built-in tables through a named group, and 132 of its 349 recorded outputs switch to one. With named groups dropped, how are the built-in tables addressed, and are those outputs adapted or left out of the reference?
- are fixed-length and variable-length binary values kept? They were named neither as kept nor as dropped
- which of Derby's built-in tables are offered? Those describing dropped or out-of-scope things (stored logic, permissions, named groups) have nothing to show
