package airhacks.zdb.schema.entity;

import java.util.Optional;
import java.util.stream.Stream;

public record Column(String name, Kind kind, String type, boolean mustHaveValue, String defaultValue,
        boolean automaticNumbering) {

    public enum Kind {
        WHOLE_NUMBER("SMALLINT", "INTEGER", "BIGINT"),
        DECIMAL_NUMBER("DECIMAL", "NUMERIC"),
        FLOATING_POINT_NUMBER("REAL", "DOUBLE"),
        FIXED_LENGTH_TEXT("CHAR"),
        LIMITED_LENGTH_TEXT("VARCHAR", "LONG VARCHAR"),
        DATE("DATE"),
        TIME("TIME"),
        TIMESTAMP("TIMESTAMP"),
        TRUE_FALSE("BOOLEAN"),
        LARGE_TEXT("CLOB"),
        LARGE_BINARY("BLOB");

        String[] typeNames;

        Kind(String... typeNames) {
            this.typeNames = typeNames;
        }

        boolean covers(String typeName) {
            return Stream.of(this.typeNames).anyMatch(typeName::equals);
        }

        public static Optional<Kind> of(String typeName) {
            return Stream.of(values()).filter(kind -> kind.covers(typeName)).findFirst();
        }
    }

    /// Derby keeps this text as the default of a column whose automatic number the application may replace.
    public static final String NUMBERED_BY_DEFAULT = "GENERATED_BY_DEFAULT";

    public boolean acceptsGivenNumber() {
        return !this.automaticNumbering || NUMBERED_BY_DEFAULT.equals(this.defaultValue);
    }

    public Optional<String> defaultLiteral() {
        return this.automaticNumbering ? Optional.empty() : Optional.ofNullable(this.defaultValue);
    }

    /// The name of the type without its sizes.
    public String typeName() {
        return this.type.contains("(") ? this.type.substring(0, this.type.indexOf('(')).strip() : this.type;
    }

    public String dataType() {
        return this.mustHaveValue ? this.type + " NOT NULL" : this.type;
    }

    public Column renamed(String newName) {
        return new Column(newName, this.kind, this.type, this.mustHaveValue, this.defaultValue, this.automaticNumbering);
    }

    public Column mustHaveValue(boolean required) {
        return new Column(this.name, this.kind, this.type, required, this.defaultValue, this.automaticNumbering);
    }

    public Column withDefault(String value) {
        return new Column(this.name, this.kind, this.type, this.mustHaveValue, value, this.automaticNumbering);
    }

    public Column withType(String newType) {
        return new Column(this.name, this.kind, newType, this.mustHaveValue, this.defaultValue, this.automaticNumbering);
    }
}
