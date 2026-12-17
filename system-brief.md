## System
- name: `zdb`
- mission: keep an application's relational data inside the application itself, defined, changed and queried in a small SQL subset, in isolated all-or-nothing units of work whose confirmed changes survive a crash
- vision: an agent stores and recalls what it knows with nothing but the SQL it already knows

## Actors
- primary: the application — defines, changes and queries its data in the process it runs in, and inspects what it has defined while it runs; agent memory, issue trackers and search engines are examples of such applications
- primary: an agent — reads what exists from the built-in tables and writes its queries on the fly, from what it already knows about SQL
- external: host storage — durable storage for confirmed changes
- external: Apache Derby's tests — the reference answer for every supported statement: its recorded outputs and the results its test classes expect

## Capabilities
1. `schema` — new — the application defines its tables, keys, constraints, indexes and views, and the application or an agent learns what exists; the system answers that through built-in tables. _(first: every other capability needs a table to work on; the order is otherwise free)_
2. `rows` — new — the application adds, changes and removes rows; the system keeps every row in line with its table's definition.
3. `query` — new — the application or an agent asks a question in the SQL subset; the system answers with the rows Derby gives for that statement.
4. `transactions` — new — the application groups changes into a unit of work; the system applies all of them or none and hides unfinished changes from other units of work.
5. `recovery` — new — the application restarts after a crash; the system restores the last confirmed state from durable storage.

## Interactions
- `rows` relies on `schema` for the table's definition
- `query` relies on `schema` for what exists
- `rows` relies on `transactions` for the unit of work its changes belong to
- `query` relies on `transactions` for seeing only finished changes
- `transactions` relies on `recovery` for a confirmed change surviving a crash
- `recovery` relies on host storage for durable storage
- `query` relies on Apache Derby's tests for the reference answer
- `schema` relies on Apache Derby's tests for the reference answer, the built-in tables included

## Language
- SQL subset — the statements zdb supports: those Derby supports, its tests answer and Out of scope does not exclude; owned by the system
- Statement — one request in the SQL subset; every request is one
- Table — a named set of rows with a definition; owned by `schema`
- Definition — the keys and constraints a table's rows must satisfy; owned by `schema`
- Built-in tables — tables zdb maintains itself that answer what exists and how it is defined; owned by `schema`
- Row — one entry of a table; owned by `rows`
- Unit of work — a group of changes applied all or none, isolated from other units of work; owned by `transactions`
- Confirmed change — a change whose unit of work finished successfully; owned by `transactions`, kept by `recovery`

## Invariants
- every request is a statement in the SQL subset
- every statement in the subset is one Derby supports; zdb adds no syntax of its own
- no row violates a constraint its table defines
- a confirmed change survives a crash; an unconfirmed one leaves no trace
- defining, changing or removing a table or view belongs to its unit of work and is undone with it

## Success measures
- for every supported statement, zdb returns the result Derby's tests record or expect

## Out of scope
- SQL that Derby does not support, standard or not — conforming to a whole standard is not a goal
- SQL that none of Derby's tests answers — there is nothing to check zdb's answer against
- a Derby feature whose cost in building zdb outweighs its use — zdb stays small; each capability names what it drops
- stored logic (procedures, functions, triggers) — logic stays in the application
- remote access — the only client is the application in whose process zdb runs
- users and permissions — whoever runs the application may do everything
- Derby compatibility (existing Derby databases, its network protocol, its clients) — only Derby's answers on the subset are the reference

## Decisions
- record: zdb is built from specs, with the answers of Derby's tests as the reference for behavior; Derby's ideas and code are reused where they fit a spec _(rejected: serving existing Derby databases, protocol and clients; rejected: taking nothing from Derby)_
- record: the subset follows Derby: SQL:1999 and later standards where Derby supports them, and Derby's own useful features such as indexes _(rejected: conforming to a whole standard; rejected: standard SQL only — it would remove indexes; rejected: zdb-specific syntax — an agent could not write queries from what it already knows)_
- record: a statement Derby supports and its tests answer is kept; it is dropped only where it makes building zdb more complex than its use justifies _(rejected: only what agent memory, issue trackers or search engines need — they are examples, not the bound; rejected: all the SQL Derby supports)_
- record: no stored logic; the `routines` capability was removed _(rejected: logic kept in the database, run on request or in reaction to a change)_
- record: zdb relies on nothing but what the application already runs on _(rejected: building on third-party components)_
- record: the answers of Derby's tests are the only success measure _(rejected: a separate check that an agent writes working queries without zdb-specific knowledge — an agent that knows SQL can use a system that answers it as Derby does)_
- record: the reference is all of Derby's tests, recorded outputs and the results its test classes expect _(rejected: recorded outputs only — they hold no answer for limiting the rows of a query, savepoints or window functions)_
- record: the built-in tables are Derby's own _(rejected: the SQL standard's catalog — Derby's tests hold no answer for it)_
- record: the build order carries no business priority _(rejected: ordering the capabilities by importance to a use)_

## Open issues
- which Derby features are dropped for making zdb more complex than their use justifies? The rule is decided, the list is not; each capability brief names its own
- how small, simple and fast is enough? zdb is to be "as simple, fast, small and efficient as possible"; no measure is stated
- does `rows` also rely on Derby's tests? The success measure covers every supported statement, the interactions name only `schema` and `query`
