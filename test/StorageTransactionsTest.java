import module java.sql;

void main() throws Exception {
    try (var writer = DriverManager.getConnection("jdbc:zdb:memory:storage-transactions;create=true");
            var reader = DriverManager.getConnection("jdbc:zdb:memory:storage-transactions")) {
        run(writer, "CREATE TABLE T (ID INT NOT NULL PRIMARY KEY, V INT, CONSTRAINT POSITIVE CHECK (V > 0))");
        run(writer, "CREATE TABLE D (V INT)");
        run(writer, "INSERT INTO T VALUES (1, 10), (2, 20)");
        run(writer, "INSERT INTO D VALUES (5), (5)");
        writer.setAutoCommit(false);

        run(writer, "INSERT INTO T VALUES (3, 30)");
        var first = writer.setSavepoint("FIRST");
        run(writer, "UPDATE T SET V = 11 WHERE ID = 1");
        run(writer, "DELETE FROM T WHERE ID = 2");
        run(writer, "INSERT INTO D VALUES (6)");
        var second = writer.setSavepoint("SECOND");
        run(writer, "UPDATE T SET V = 12 WHERE ID = 1");
        run(writer, "UPDATE T SET V = 13 WHERE ID = 1");
        run(writer, "DELETE FROM D WHERE V = 5");
        equal("reader sees committed rows", "[[1, 10], [2, 20]]", rows(reader, "SELECT ID, V FROM T ORDER BY ID"));
        writer.rollback(second);
        equal("second savepoint restores repeated updates", "[[1, 11], [3, 30]]", rows(writer, "SELECT ID, V FROM T ORDER BY ID"));
        equal("second savepoint restores identical rows", "[[5], [5], [6]]", rows(writer, "SELECT V FROM D ORDER BY V"));
        writer.releaseSavepoint(second);
        writer.rollback(first);
        equal("first savepoint restores updates and deletes", "[[1, 10], [2, 20], [3, 30]]", rows(writer, "SELECT ID, V FROM T ORDER BY ID"));
        equal("first savepoint restores other table", "[[5], [5]]", rows(writer, "SELECT V FROM D ORDER BY V"));

        rejects(writer, "INSERT INTO T VALUES (4, 40), (1, 50)", "23505");
        rejects(writer, "UPDATE T SET ID = 1 WHERE ID = 2", "23505");
        rejects(writer, "UPDATE T SET V = -1", "23513");
        equal("failed statements preserve earlier work", "[[1, 10], [2, 20], [3, 30]]", rows(writer, "SELECT ID, V FROM T ORDER BY ID"));
        run(writer, "INSERT INTO T VALUES (4, 40)");
        writer.commit();
        equal("reader sees committed work", "[[1, 10], [2, 20], [3, 30], [4, 40]]", rows(reader, "SELECT ID, V FROM T ORDER BY ID"));

        run(writer, "UPDATE T SET V = 50 WHERE ID = 1");
        run(writer, "DELETE FROM T WHERE ID = 4");
        writer.rollback();
        equal("rollback leaves reader unaffected", "[[1, 10], [2, 20], [3, 30], [4, 40]]", rows(reader, "SELECT ID, V FROM T ORDER BY ID"));

        run(writer, "CREATE TABLE P (ID INT NOT NULL PRIMARY KEY)");
        run(writer, "CREATE TABLE C (ID INT NOT NULL PRIMARY KEY, P INT, CONSTRAINT CP FOREIGN KEY (P) REFERENCES P (ID) ON DELETE CASCADE)");
        run(writer, "CREATE TABLE G (C INT, CONSTRAINT GC FOREIGN KEY (C) REFERENCES C (ID))");
        run(writer, "INSERT INTO P VALUES (1), (2)");
        run(writer, "INSERT INTO C VALUES (10, 1), (20, 2)");
        run(writer, "INSERT INTO G VALUES (20)");
        writer.commit();
        run(writer, "INSERT INTO P VALUES (3)");
        rejects(writer, "INSERT INTO C VALUES (30, 99)", "23503");
        rejects(writer, "DELETE FROM P", "23503");
        equal("failed cascade preserves parents and earlier work", "[[1], [2], [3]]", rows(writer, "SELECT ID FROM P ORDER BY ID"));
        equal("failed cascade preserves children", "[[10, 1], [20, 2]]", rows(writer, "SELECT ID, P FROM C ORDER BY ID"));
        equal("failed cascade preserves references", "[[20]]", rows(writer, "SELECT C FROM G"));
        writer.rollback();
    }
}

void run(Connection connection, String sql) throws SQLException {
    try (var statement = connection.createStatement()) {
        statement.executeUpdate(sql);
    }
}

String rows(Connection connection, String sql) throws SQLException {
    try (var statement = connection.createStatement(); var result = statement.executeQuery(sql)) {
        var rows = new ArrayList<List<Object>>();
        while (result.next()) {
            var row = new ArrayList<Object>();
            for (var column = 1; column <= result.getMetaData().getColumnCount(); column++) {
                row.add(result.getObject(column));
            }
            rows.add(row);
        }
        return rows.toString();
    }
}

void rejects(Connection connection, String sql, String expected) throws SQLException {
    try {
        run(connection, sql);
    } catch (SQLException failure) {
        equal(sql + " SQL state", expected, failure.getSQLState());
        return;
    }
    throw new AssertionError(sql + " unexpectedly succeeded");
}

void equal(String subject, Object expected, Object actual) {
    if (!expected.equals(actual)) {
        throw new AssertionError(subject + ": expected " + expected + " but was " + actual);
    }
}
