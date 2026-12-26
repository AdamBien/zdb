import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;

void main() throws Exception {
    try (Connection connection = DriverManager.getConnection("jdbc:zdb:memory:physical-index-test;create=true");
            var statement = connection.createStatement()) {
        statement.executeUpdate("CREATE TABLE T (A INT, B INT, C INT)");
        statement.executeUpdate("CREATE INDEX I_FIRST ON T (A)");
        statement.executeUpdate("CREATE INDEX I_LAST ON T (C)");
        statement.executeUpdate("CREATE INDEX I_COMPOSITE ON T (A, C)");
        statement.executeUpdate("INSERT INTO T VALUES (1, 10, 100), (2, 20, 200), (1, 11, 300)");

        try (var found = statement.executeQuery("SELECT C FROM T WHERE A = 1 ORDER BY C")) {
            assert found.next() && found.getInt(1) == 100;
            assert found.next() && found.getInt(1) == 300;
            assert !found.next();
        }
        try (var found = statement.executeQuery("SELECT A FROM T WHERE C >= 200 ORDER BY C DESC")) {
            assert found.next() && found.getInt(1) == 1;
            assert found.next() && found.getInt(1) == 2;
            assert !found.next();
        }
        try (var found = statement.executeQuery("SELECT B FROM T WHERE A = 1 AND C BETWEEN 200 AND 400")) {
            assert found.next() && found.getInt(1) == 11;
            assert !found.next();
        }

        equal("indexed update", 1, statement.executeUpdate("UPDATE T SET C = 400 WHERE A = 2"));
        equal("indexed delete", 1, statement.executeUpdate("DELETE FROM T WHERE C = 400"));
        try (var found = statement.executeQuery("SELECT COUNT(*) FROM T")) {
            found.next();
            equal("remaining rows", 2L, found.getLong(1));
        }
    }
}

static void equal(String subject, long expected, long actual) {
    if (expected != actual) {
        throw new AssertionError(subject + " expected " + expected + " but was " + actual);
    }
}
