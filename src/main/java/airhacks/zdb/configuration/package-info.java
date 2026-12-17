/// # Configuration
/// > Read what the application configures for zdb, from its properties files and its system properties.
///
/// ## Decisions
/// - D1 — The class of the zcfg library is copied into this package under zdb's own name. _(why: zdb is a library; an application that copies zcfg itself keeps its own class and its own loaded values; rejected: the library's original package)_
package airhacks.zdb.configuration;
