package airhacks.zdb.jdbc.boundary;

import static airhacks.zdb.jdbc.Requirement.Rn.*;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import airhacks.zdb.jdbc.Requirement;
import airhacks.zdb.jdbc.control.Address;
import airhacks.zdb.jdbc.control.Catalog;
import airhacks.zdb.jdbc.control.Catalog.Listing;

/// What the platform asks about a database: what exists in it, and what zdb is.
/// Each public method answers the call of the same name of the platform's interface.
public class Description {

    static final String PRODUCT = "zdb";
    static final String UNRELEASED = "unreleased";
    static final String ONLY_USER = "APP";
    static final String NAME_QUOTE = "\"";
    static final int PLATFORM_MAJOR_VERSION = 4;
    static final int PLATFORM_MINOR_VERSION = 3;

    OpenConnection connection;

    Description(OpenConnection connection) {
        this.connection = connection;
    }

    ResultSet rows(Listing listing) {
        return AnsweredRows.of(this.connection, listing);
    }

    @Requirement({ R9_1, R9_2 })
    public ResultSet getTables(String catalog, String schemaPattern, String tablePattern, String[] types) throws SQLException {
        this.connection.requireOpen();
        return rows(Catalog.tables(this.connection.session, schemaPattern, tablePattern, types));
    }

    @Requirement({ R9_1, R9_2 })
    public ResultSet getColumns(String catalog, String schemaPattern, String tablePattern, String columnPattern)
            throws SQLException {
        this.connection.requireOpen();
        return rows(Catalog.columns(this.connection.session, schemaPattern, tablePattern, columnPattern));
    }

    @Requirement({ R9_1, R9_2 })
    public ResultSet getPrimaryKeys(String catalog, String schema, String table) throws SQLException {
        this.connection.requireOpen();
        return rows(Catalog.primaryKeys(this.connection.session, schema, table));
    }

    @Requirement({ R9_1, R9_2 })
    public ResultSet getIndexInfo(String catalog, String schema, String table, boolean unique, boolean approximate)
            throws SQLException {
        this.connection.requireOpen();
        return rows(Catalog.indexes(this.connection.session, schema, table, unique));
    }

    @Requirement({ R9_1, R9_2 })
    public ResultSet getSchemas() throws SQLException {
        return getSchemas(null, null);
    }

    public ResultSet getSchemas(String catalog, String schemaPattern) throws SQLException {
        this.connection.requireOpen();
        return rows(Catalog.schemas(this.connection.session, schemaPattern));
    }

    public ResultSet getTableTypes() throws SQLException {
        this.connection.requireOpen();
        return rows(Catalog.tableTypes());
    }

    public ResultSet getCatalogs() throws SQLException {
        this.connection.requireOpen();
        return rows(Catalog.catalogs());
    }

    public java.sql.Connection getConnection() {
        return this.connection.exposed;
    }

    public String getURL() {
        return this.connection.connection.address();
    }

    /// zdb knows no users; Derby names the one user of such a database `APP`.
    public String getUserName() {
        return ONLY_USER;
    }

    public String getDatabaseProductName() {
        return PRODUCT;
    }

    public String getDatabaseProductVersion() {
        return Optional.ofNullable(Description.class.getPackage().getImplementationVersion()).orElse(UNRELEASED);
    }

    public String getDriverName() {
        return PRODUCT;
    }

    public String getDriverVersion() {
        return getDatabaseProductVersion();
    }

    public int getDriverMajorVersion() {
        return ZdbDriver.MAJOR_VERSION;
    }

    public int getDriverMinorVersion() {
        return ZdbDriver.MINOR_VERSION;
    }

    public int getDatabaseMajorVersion() {
        return ZdbDriver.MAJOR_VERSION;
    }

    public int getDatabaseMinorVersion() {
        return ZdbDriver.MINOR_VERSION;
    }

    public int getJDBCMajorVersion() {
        return PLATFORM_MAJOR_VERSION;
    }

    public int getJDBCMinorVersion() {
        return PLATFORM_MINOR_VERSION;
    }

    public String getIdentifierQuoteString() {
        return NAME_QUOTE;
    }

    public String getSearchStringEscape() {
        return "";
    }

    public String getExtraNameCharacters() {
        return "";
    }

    public String getCatalogSeparator() {
        return "";
    }

    public String getCatalogTerm() {
        return "";
    }

    public String getSchemaTerm() {
        return "SCHEMA";
    }

    public boolean storesUpperCaseIdentifiers() {
        return true;
    }

    public boolean supportsTransactions() {
        return true;
    }

    public boolean supportsSavepoints() {
        return true;
    }

    public boolean supportsBatchUpdates() {
        return true;
    }

    public boolean supportsTransactionIsolationLevel(int level) {
        return level == java.sql.Connection.TRANSACTION_READ_COMMITTED;
    }

    public int getDefaultTransactionIsolation() {
        return java.sql.Connection.TRANSACTION_READ_COMMITTED;
    }

    public boolean isReadOnly() {
        return false;
    }

    @Override
    public String toString() {
        return PRODUCT + " at " + getURL().substring(Address.PREFIX.length());
    }
}
