import airhacks.zdb.recovery.boundary.Databases;
import airhacks.zdb.recovery.control.RunningDatabase;
import airhacks.zdb.rows.boundary.RowStatements;
import airhacks.zdb.schema.boundary.SchemaStatements;
import airhacks.zdb.schema.control.Rejection;
import airhacks.zdb.transactions.boundary.TransactionStatements;
import airhacks.zdb.transactions.control.Session;

/// A second application for the recovery tests: starts the database at the place in the first argument,
/// runs the statements that follow, says "ready", and then either holds the database until its input ends (HOLD)
/// or ends at once without a stop of the database (HALT), as a crash does.
/// A rejected start or statement is said before that, by its SQL state.
void main(String... args) throws IOException {
    var running = started(Path.of(args[0]));
    var session = new Session(running.work());
    var transactions = new TransactionStatements(session, running.definitions());
    var schema = new SchemaStatements(running.definitions());
    var rows = new RowStatements(running.definitions(), running.storedRows());
    var last = args[args.length - 1];
    for (var sql : List.of(args).subList(1, args.length - 1)) {
        try {
            switch (sql.split(" ")[0]) {
                case "AUTOCOMMIT" -> transactions.chooseConfirmation(sql);
                case "CREATE" -> session.run(unit -> schema.defineTable(unit, sql));
                case "ALTER" -> session.run(unit -> schema.changeTable(unit, sql));
                case "DROP" -> session.run(unit -> schema.removeTable(unit, sql));
                case "UPDATE" -> session.run(unit -> rows.changeRows(unit, sql));
                case "DELETE" -> session.run(unit -> rows.removeRows(unit, sql));
                case "TRUNCATE" -> session.run(unit -> rows.emptyTable(unit, sql));
                default -> session.run(unit -> rows.addRows(unit, sql));
            }
        } catch (Rejection rejection) {
            IO.println(rejection.sqlState());
        }
    }
    IO.println("ready");
    if ("HOLD".equals(last)) {
        System.in.read();
    }
    Runtime.getRuntime().halt(0);
}

static RunningDatabase started(Path place) {
    try {
        return new Databases().startDatabase(place).running();
    } catch (Rejection rejection) {
        IO.println(rejection.sqlState());
        Runtime.getRuntime().halt(1);
        throw rejection;
    }
}
