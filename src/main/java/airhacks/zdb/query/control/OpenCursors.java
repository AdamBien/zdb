package airhacks.zdb.query.control;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import airhacks.zdb.query.entity.Cursor;
import airhacks.zdb.schema.control.Rejection.Reason;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// The open cursors of one session, by name. A cursor ends with its unit of work.
public class OpenCursors {

    Map<String, Cursor> cursors = new HashMap<>();

    public void requireFree(String name) {
        if (this.cursors.containsKey(name)) {
            throw Reason.CURSOR_EXISTS.of(name);
        }
    }

    public void open(UnitOfWork unit, Cursor cursor) {
        requireFree(cursor.name());
        this.cursors.put(cursor.name(), cursor);
        unit.onEnd(() -> this.cursors.remove(cursor.name(), cursor));
    }

    public Cursor open(String name) {
        return Optional.ofNullable(this.cursors.get(name)).orElseThrow(() -> Reason.NO_SUCH_CURSOR.of(name));
    }

    public void close(String name) {
        this.cursors.remove(open(name).name());
    }
}
