package airhacks.zdb;

import static java.lang.annotation.ElementType.PACKAGE;
import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.SOURCE;
import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Why this type or package exists, when the reason is a technical concern rather than a
/// business component's responsibility. Marks only what would not exist without the concern —
/// a class that emits an event participates in observability, it is not observability.
///
/// On a package when the whole business component serves the concern, on a type when it is
/// scattered across components that serve something else. Never the same kind twice for one
/// class; a type may carry a kind its package does not declare.
///
/// Retained in source only: every consumer — the reader, the agent, javadoc — reads the
/// source, and the jar stays free of the metadata.
@Documented
@Retention(SOURCE)
@Target({ TYPE, PACKAGE })
public @interface Concern {

    Kind value();

    /// A kind is admitted only when its members are few, would not exist without the concern,
    /// and the application — not the platform — implements it. Each kind states what does not
    /// qualify — the exclusions carry the information.
    enum Kind {

        /// Exists to record what the process did, whatever the transport. Not this: a class
        /// that emits an event in passing, such as a session or a journal.
        OBSERVABILITY
    }
}
