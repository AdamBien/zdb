package airhacks.zdb.jdbc.control;

import java.util.Properties;
import java.util.stream.Stream;

/// What a connection address says: the database it names, without storage or at a place,
/// and whether a missing database is created. Every other attribute is ignored.
public record Address(String text, boolean withoutStorage, String database, boolean create) {

    public static final String PREFIX = "jdbc:zdb:";
    static final String WITHOUT_STORAGE = "memory:";
    static final String ATTRIBUTE_START = ";";
    static final String CREATE = "create";
    static final String CREATE_ATTRIBUTE = CREATE + "=true";

    public static boolean isOfZdb(String text) {
        return text != null && text.startsWith(PREFIX);
    }

    /// As with Derby, an attribute comes in the address or in the properties beside it.
    public static Address of(String text, Properties properties) {
        var parts = text.substring(PREFIX.length()).split(ATTRIBUTE_START);
        var named = parts.length == 0 ? "" : parts[0].strip();
        var withoutStorage = named.startsWith(WITHOUT_STORAGE);
        var database = withoutStorage ? named.substring(WITHOUT_STORAGE.length()) : named;
        return new Address(text, withoutStorage, database, asksForCreation(parts, properties));
    }

    static boolean asksForCreation(String[] parts, Properties properties) {
        var inAddress = Stream.of(parts).skip(1).map(String::strip).anyMatch(CREATE_ATTRIBUTE::equalsIgnoreCase);
        return inAddress || properties != null && Boolean.parseBoolean(properties.getProperty(CREATE));
    }

    public boolean namesDatabase() {
        return !this.database.isBlank();
    }
}
