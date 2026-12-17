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
