package airhacks.zdb.transactions.control;

import static airhacks.zdb.transactions.Requirement.Rn.*;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import airhacks.zdb.transactions.Requirement;
import airhacks.zdb.transactions.control.Rejection.Reason;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// Derby's built-in tables for locks and running units of work, with the names and columns they have in Derby.
/// The writer role covers the whole database, so its row names no table.
public interface WorkTables {

    String LOCKS = "LOCK_TABLE";
    String UNITS_OF_WORK = "TRANSACTION_TABLE";
    String EXCLUSIVE = "X";
    String GRANTED = "GRANT";

    static List<String> columns(String table) {
        return switch (table) {
            case LOCKS -> List.of("XID", "TYPE", "MODE", "TABLENAME", "LOCKNAME", "STATE", "TABLETYPE", "LOCKCOUNT", "INDEXNAME");
            case UNITS_OF_WORK -> List.of("XID", "GLOBAL_XID", "USERNAME", "TYPE", "STATUS", "FIRST_INSTANT", "SQL_TEXT");
            default -> throw Reason.SYNTAX.of(table);
        };
    }

    @Requirement({ R10_1, R10_2, R10_3, R10_4 })
    static List<List<Object>> rows(RunningWork runningWork, String table) {
        return switch (table) {
            case LOCKS -> runningWork.open().stream().filter(UnitOfWork::holdsWriterRole).flatMap(WorkTables::locks).toList();
            case UNITS_OF_WORK -> runningWork.open().stream().map(WorkTables::unitOfWork).toList();
            default -> throw Reason.SYNTAX.of(table);
        };
    }

    static Stream<List<Object>> locks(UnitOfWork unit) {
        var xid = String.valueOf(unit.id());
        return Stream.concat(
                Stream.of(row(xid, "DATABASE", EXCLUSIVE, null, "Writerrole", GRANTED, null, "1", null)),
                unit.lockedTables().stream().map(name -> row(xid, "TABLE", EXCLUSIVE, name, "Tablelock", GRANTED, "T", "1", null)));
    }

    static List<Object> unitOfWork(UnitOfWork unit) {
        var status = unit.holdsWriterRole() ? "ACTIVE" : "IDLE";
        return row(String.valueOf(unit.id()), null, "APP", "UserTransaction", status, null, null);
    }

    static List<Object> row(Object... values) {
        return Arrays.asList(values);
    }
}
