import module java.sql;
import airhacks.zdb.recovery.boundary.Databases;

/// A second application for the jdbc tests. It works on the database at the place in the second argument and then ends
/// in order, without a stop of the database. CONNECTED lets a connection start the database;
/// STARTED starts it through recovery first and then connects to it.
void main(String... args) throws SQLException {
    var place = Path.of(args[1]);
    if ("STARTED".equals(args[0])) {
        new Databases().startDatabase(place);
    }
    try (var connection = DriverManager.getConnection("jdbc:zdb:" + place + ";create=true");
            var statement = connection.createStatement()) {
        statement.executeUpdate("CREATE TABLE T (ID INT NOT NULL PRIMARY KEY, NAME VARCHAR(10))");
        statement.executeUpdate("INSERT INTO T VALUES (1, 'a'), (2, 'b')");
    }
    IO.println("ready");
}
