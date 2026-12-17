package airhacks.zdb.jdbc.boundary;

import static airhacks.zdb.jdbc.Requirement.Rn.*;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.Properties;
import java.util.logging.Logger;
import airhacks.zdb.jdbc.Requirement;
import airhacks.zdb.jdbc.control.Address;
import airhacks.zdb.jdbc.control.Failure;

/// The way of the application to zdb through the standard database interface of the platform.
/// The platform finds this driver by itself and hands it every connection address.
public class ZdbDriver implements Driver {

    static final int MAJOR_VERSION = 1;
    static final int MINOR_VERSION = 0;
    static final ZdbDriver REGISTERED = registered();

    /// The platform loads this class by itself, and a loaded driver has to announce itself to the platform.
    static ZdbDriver registered() {
        var driver = new ZdbDriver();
        try {
            DriverManager.registerDriver(driver);
        } catch (SQLException failure) {
            throw new IllegalStateException(failure);
        }
        return driver;
    }

    /// As the platform asks, an address of another driver gets no connection and no error.
    @Override
    @Requirement({ R1_1, R1_2, R1_3, R1_4, R1_5, R1_6, R1_7, R1_8, R1_9, R1_10, R1_11, R2_1, R2_2, R2_3, R2_4, R2_5, R2_6, R2_7,
            R12_1, R12_2 })
    public java.sql.Connection connect(String address, Properties attributes) throws SQLException {
        if (!Address.isOfZdb(address)) {
            return null;
        }
        return OpenConnection.to(Address.of(address, attributes));
    }

    @Override
    public boolean acceptsURL(String address) {
        return Address.isOfZdb(address);
    }

    @Override
    public DriverPropertyInfo[] getPropertyInfo(String address, Properties attributes) {
        return new DriverPropertyInfo[0];
    }

    @Override
    public int getMajorVersion() {
        return MAJOR_VERSION;
    }

    @Override
    public int getMinorVersion() {
        return MINOR_VERSION;
    }

    /// zdb answers a SQL subset, so it does not claim the whole of the platform's interface.
    @Override
    public boolean jdbcCompliant() {
        return false;
    }

    @Override
    public Logger getParentLogger() throws SQLFeatureNotSupportedException {
        throw (SQLFeatureNotSupportedException) Failure.NOT_SUPPORTED.of("Driver.getParentLogger");
    }
}
