/// # zdb
/// > Keep an application's relational data inside the application itself, defined, changed and queried in a small SQL subset, in isolated all-or-nothing units of work whose confirmed changes survive a crash.
///
/// ## Vision
/// - An agent stores and recalls what it knows with nothing but the SQL it already knows.
///
/// ## Components
/// - `schema` may call `transactions`; `transactions` may only read the definitions of `schema`.
/// - `transactions` may call `recovery` and `configuration`.
/// - `rows` may call `schema`, `transactions` and `query`.
/// - `query` may call `schema`, `rows` and `transactions`.
/// - `recovery` may call `schema`, `rows` and `transactions`.
/// - `sessions` may call `schema`, `rows`, `query`, `transactions` and `recovery`.
/// - `jdbc` may call `recovery`, `sessions` and `schema`.
///
/// ## Stack
/// - zb · zunit · zcfg · java-conventions · library jar · base package `airhacks.zdb`
package airhacks.zdb;
