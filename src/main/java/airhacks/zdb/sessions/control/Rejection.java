package airhacks.zdb.sessions.control;

/// The one error a session gives, whichever capability rejected the request: Derby's SQL state and text.
public class Rejection extends RuntimeException {

    String sqlState;

    Rejection(String sqlState, String text, RuntimeException cause) {
        super(text, cause);
        this.sqlState = sqlState;
    }

    static Rejection of(airhacks.zdb.schema.control.Rejection cause) {
        return new Rejection(cause.sqlState(), cause.getMessage(), cause);
    }

    static Rejection of(airhacks.zdb.transactions.control.Rejection cause) {
        return new Rejection(cause.sqlState(), cause.getMessage(), cause);
    }

    public String sqlState() {
        return this.sqlState;
    }

    @Override
    public String toString() {
        return "ERROR %s: %s".formatted(this.sqlState, getMessage());
    }
}
