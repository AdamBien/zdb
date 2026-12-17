/// # Schema
/// > Keep every definition the application makes and answer what exists and how it is defined through built-in tables.
///
/// ## Boundary
/// - `define-schema` — name a group of tables
/// - `switch-schema` — choose the schema that unqualified names refer to
/// - `remove-schema` — remove an empty schema
/// - `define-table` — name a table and state its columns, keys and constraints
/// - `change-table` — add a column, add or remove a key or constraint, or alter a column
/// - `rename-table` — give a table a new name
/// - `rename-column` — give a column a new name
/// - `remove-table` — remove a table and its rows
/// - `define-index` — name an index over columns of a table
/// - `rename-index` — give an index a new name
/// - `remove-index` — remove an index
/// - `define-view` — name a view and the question it stands for
/// - `remove-view` — remove a view
/// - `define-sequence` — name a generator of numbers
/// - `remove-sequence` — remove a sequence
/// - `define-synonym` — give a table or view a second name
/// - `remove-synonym` — remove a synonym
/// - `declare-temporary-table` — name a table that lives for one session
///
/// ## Requirements
/// ### R1: Define a table
/// - R1.1 — When the application defines a table with a name and at least one column, the BC shall keep the definition.
/// - R1.2 — The BC shall support these kinds of value: whole number, decimal number, floating-point number, fixed-length text, limited-length text, date, time, timestamp, true/false, large text, large binary.
/// - R1.3 — The BC shall accept for each column the options "must have a value", "default value" and "automatic numbering".
/// - R1.4 — The BC shall accept in a table definition one primary key, unique keys, foreign keys and checks.
/// - R1.5 — The BC shall accept for each foreign key what happens when the application removes the row it points to.
/// - R1.6 — If a table, view or synonym of the same name exists in the schema, then the BC shall reject the definition and change nothing.
/// - R1.7 — If a column has a kind of value that R1.2 does not list, then the BC shall reject the definition.
/// - R1.8 — If a foreign key points to a table or key that does not exist, then the BC shall reject the definition.
/// - R1.9 — If Derby rejects the same table definition, then the BC shall reject it with the error that Derby gives.
///
/// ### R2: Change a table
/// - R2.1 — When the application adds a column to a table, the BC shall keep the column in the table definition.
/// - R2.2 — When the application adds a key or constraint to a table, the BC shall keep it in the table definition.
/// - R2.3 — When the application removes a key or constraint from a table, the BC shall remove it from the table definition.
/// - R2.4 — When the application alters a column of a table, the BC shall keep the altered column in the table definition.
/// - R2.5 — If existing rows violate the key or constraint to add, then the BC shall reject the change and leave the table as it was.
/// - R2.6 — If the table to change does not exist, then the BC shall reject the change with the error that Derby gives.
/// - R2.7 — If Derby rejects the same change, then the BC shall reject it with the error that Derby gives.
///
/// ### R3: Rename a table, column or index
/// - R3.1 — When the application renames a table, a column or an index, the BC shall keep the definition under the new name only.
/// - R3.2 — If the name to rename does not exist, then the BC shall reject the request with the error that Derby gives.
/// - R3.3 — If the new name is already taken, then the BC shall reject the request with the error that Derby gives.
///
/// ### R4: Remove a table
/// - R4.1 — When the application removes a table, the BC shall remove the definition of the table, its keys, its constraints and its indexes.
/// - R4.2 — If the table to remove does not exist, then the BC shall reject the request with the error that Derby gives.
/// - R4.3 — If a view or a foreign key of another table relies on the table to remove, then the BC shall give the response that Derby gives.
///
/// ### R5: Define and remove an index
/// - R5.1 — When the application defines an index with a name, a table and at least one of its columns, the BC shall keep the definition.
/// - R5.2 — When the application defines an index with the option "no two rows share these values", the BC shall keep that option with the definition.
/// - R5.3 — If the table or a column of the index does not exist, then the BC shall reject the definition with the error that Derby gives.
/// - R5.4 — If an index of the same name exists in the schema, then the BC shall reject the definition and change nothing.
/// - R5.5 — When the application removes an index, the BC shall remove its definition.
/// - R5.6 — If the index to remove does not exist, then the BC shall reject the request with the error that Derby gives.
///
/// ### R6: Define and remove a view
/// - R6.1 — When the application defines a view with a name and a question in the SQL subset, the BC shall keep the definition.
/// - R6.2 — If the question of the view names something that does not exist, then the BC shall reject the definition with the error that Derby gives.
/// - R6.3 — If a table, view or synonym of the same name exists in the schema, then the BC shall reject the definition and change nothing.
/// - R6.4 — When the application removes a view, the BC shall remove its definition.
/// - R6.5 — If the view to remove does not exist, then the BC shall reject the request with the error that Derby gives.
///
/// ### R7: Define, switch and remove a schema
/// - R7.1 — When the application defines a schema with a name, the BC shall keep the schema.
/// - R7.2 — When the application switches to a schema, the BC shall resolve every later unqualified name in that schema.
/// - R7.3 — While the application has switched to no schema, the BC shall resolve unqualified names in the schema that Derby uses by default.
/// - R7.4 — When the application removes an empty schema, the BC shall remove it.
/// - R7.5 — If a schema of the same name exists, then the BC shall reject the definition with the error that Derby gives.
/// - R7.6 — If the schema to switch to or to remove does not exist, then the BC shall reject the request with the error that Derby gives.
/// - R7.7 — If the schema to remove is not empty, then the BC shall give the response that Derby gives.
///
/// ### R8: Define and remove a sequence or synonym
/// - R8.1 — When the application defines a sequence with a name, the BC shall keep the definition.
/// - R8.2 — When the application defines a synonym for a table or view, the BC shall keep the definition.
/// - R8.3 — If the name of the sequence or synonym is already taken in the schema, then the BC shall reject the definition with the error that Derby gives.
/// - R8.4 — When the application removes a sequence or a synonym, the BC shall remove its definition.
/// - R8.5 — If the sequence or synonym to remove does not exist, then the BC shall reject the request with the error that Derby gives.
///
/// ### R9: Declare a temporary table
/// - R9.1 — When the application declares a temporary table, the BC shall keep the definition for the session of the application.
/// - R9.2 — When the session of the application ends, the BC shall remove every temporary table of that session.
///
/// ### R10: Answer what exists
/// - R10.1 — The BC shall offer the built-in tables of Derby for schemas, tables, columns, indexes, keys and constraints, checks, foreign keys, views, sequences, synonyms, dependencies and statistics.
/// - R10.2 — The BC shall give each built-in table the name and the columns that it has in Derby.
/// - R10.3 — While a definition exists, the BC shall show it in the built-in tables with the rows that Derby gives for the same definition.
/// - R10.4 — When the application removes a definition, the BC shall remove its rows from the built-in tables.
/// - R10.5 — While the application has defined nothing, the BC shall show the built-in tables themselves in the built-in tables.
/// - R10.6 — The BC shall offer no built-in table of Derby that R10.1 does not list.
///
/// ### R11: Definitions belong to a unit of work
/// - R11.1 — When the unit of work of a definition, change or removal is undone, the BC shall restore the definitions and the built-in tables to their earlier state.
/// - R11.2 — If the application stops before the unit of work of a definition, change or removal finishes, then the BC shall keep no trace of it.
///
/// ### R12: Definition as a statement
/// - R12.1 — Where the definition-as-statement feature is included, the BC shall return the statement that defines a table, an index or a view.
///
/// ## Entities
/// - Schema, Table, Column, Key, Constraint, Index, View, Sequence, Synonym
///
/// ## Decisions
/// - D1 — The built-in tables are Derby's own, with the same names, columns and rows. _(why: Derby's tests stay the reference; rejected: the SQL standard's catalog, for which Derby's tests hold no answer; both, twice the catalog)_
/// - D2 — Reading the built-in tables is a question asked through `query`. _(why: zdb adds no syntax of its own; rejected: an inspection operation of this BC)_
/// - D3 — The definition as a statement is optional and built later, from what Derby's separate tool offers. _(why: migrate what is available, extend later; rejected: a zdb statement for it now)_
/// - D4 — Sequences, synonyms, temporary tables, automatic numbering and renaming are kept. _(why: useful and not judged to complicate the build; rejected: dropping them)_
/// - D5 — Columns hold numbers, text, date, time, timestamp, true/false, large text and large binary. _(why: agent memory and documents need large values; rejected: these without the large kinds; everything Derby has)_
/// - D6 — Wherever this spec states no response, Derby's tests decide it. _(why: Derby's tests are the reference; rejected: specifying each response by hand)_
/// - D7 — Named schemas are kept. _(why: Derby addresses its built-in tables through one and 132 of its 349 recorded outputs switch to one; rejected: no schemas; two fixed schemas)_
/// - D8 — Fixed-length and variable-length binary values are dropped. _(why: large binary covers the need and their wording is Derby's own; rejected: keeping all of Derby's binary kinds)_
/// - D9 — The built-in tables offered are those with content, and those that serve observability. _(why: the application inspects and observes itself; rejected: all of Derby's built-in tables, the rest empty)_
///
/// ## References
/// - [Apache Derby manuals](https://db.apache.org/derby/manuals/) — the Reference Manual's "Derby system tables" chapter defines the built-in tables (governs R10); its statement chapters define the answers D6 defers to
///
/// ## Out of scope
/// - Constraints checked only when the unit of work finishes; the BC checks every constraint at each change.
/// - XML values, user-defined kinds of value, and fixed-length or variable-length binary values.
/// - The catalog that the SQL standard defines; Derby does not have it.
/// - Built-in tables for stored logic, permissions and Derby's internal storage.
/// - Stored logic, users and permissions; the system excludes them.
package airhacks.zdb.schema;
