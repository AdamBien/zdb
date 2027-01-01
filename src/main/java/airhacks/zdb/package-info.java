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
/// ## Decisions
/// - D1 — The components emit events of the JDK Flight Recorder, and the application decides whether and where to record. _(why: zdb is a library in the process of the application, so a recording of that process holds the events of zdb; rejected: a setting of zdb that starts a recording; a component that reads recordings)_
/// - D2 — The wait for the writer role has no event of its own. _(why: the JDK records it as `jdk.JavaMonitorWait` with the thread that ended the wait; rejected: an event of zdb for the same wait)_
/// - D3 — Events carry no identifier that joins them. _(why: a statement runs on one thread, so the thread and the time join its events; rejected: a correlation identifier as in zsmith)_
///
/// ## Stack
/// - zb · zunit · zcfg · java-conventions · library jar · base package `airhacks.zdb`
package airhacks.zdb;
