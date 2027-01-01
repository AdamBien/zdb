package airhacks.zdb.query.control;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import airhacks.zdb.rows.control.Values;
import airhacks.zdb.schema.control.Rejection.Reason;
import airhacks.zdb.schema.entity.Column;
import airhacks.zdb.schema.entity.Column.Kind;

/// Converts a value to a named type when a question asks for it.
public interface Conversion {

    Map<String, String> TYPE_NAMES = Map.of("INT", "INTEGER", "DOUBLE PRECISION", "DOUBLE", "FLOAT", "DOUBLE", "DEC",
            "DECIMAL", "CHARACTER", "CHAR", "CHARACTER VARYING", "VARCHAR", "CHAR VARYING", "VARCHAR");
    DateTimeFormatter TIMESTAMP_TEXT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.S");
    DateTimeFormatter TIME_TEXT = DateTimeFormatter.ofPattern("HH:mm:ss");

    /// A column that stands for the type, so the sizes of the type apply as they do in a table.
    static Column typed(String type) {
        var open = type.indexOf('(');
        var name = (open < 0 ? type : type.substring(0, open)).strip().toUpperCase(Locale.ROOT);
        var sizes = open < 0 ? "" : type.substring(open);
        var typeName = TYPE_NAMES.getOrDefault(name, name);
        var kind = Kind.of(typeName).orElseThrow(() -> Reason.NO_SUCH_TYPE.of(typeName));
        return new Column("", kind, typeName + sizes, false, null, false);
    }

    static Kind kind(String type) {
        return typed(type).kind();
    }

    static Object convert(Object value, String type) {
        if (value == null) {
            return null;
        }
        var column = typed(type);
        return switch (column.kind()) {
            case WHOLE_NUMBER -> Values.whole(column, number(value, column));
            case DECIMAL_NUMBER -> Values.decimal(column, number(value, column));
            case FLOATING_POINT_NUMBER -> number(value, column).doubleValue();
            case FIXED_LENGTH_TEXT -> fixedLength(text(value), Values.size(column, 1, 1));
            case LIMITED_LENGTH_TEXT -> cut(text(value), Values.size(column, 1, Values.UNLIMITED));
            case LARGE_TEXT -> text(value);
            case DATE -> value instanceof LocalDateTime timestamp ? timestamp.toLocalDate() : temporal(value, column);
            case TIME -> value instanceof LocalDateTime timestamp ? timestamp.toLocalTime() : temporal(value, column);
            case TIMESTAMP -> temporal(value, column);
            case TRUE_FALSE -> trueFalse(value, column);
            case LARGE_BINARY -> throw Reason.NOT_IMPLEMENTED.of("values for " + column.typeName());
        };
    }

    static BigDecimal number(Object value, Column column) {
        return switch (value) {
            case Number number -> ValueOrder.decimal(number);
            case String text -> number(text, column.typeName());
            default -> throw Reason.NOT_CONVERTIBLE.of(ValueOrder.typeName(value), column.typeName());
        };
    }

    static BigDecimal number(String text, String typeName) {
        try {
            return new BigDecimal(text.strip());
        } catch (NumberFormatException _) {
            throw Reason.INVALID_TEXT_FOR_TYPE.of(typeName);
        }
    }

    static String text(Object value) {
        return switch (value) {
            case BigDecimal decimal -> decimal.toPlainString();
            case LocalDateTime timestamp -> timestamp.format(TIMESTAMP_TEXT);
            case LocalTime time -> time.format(TIME_TEXT);
            default -> String.valueOf(value);
        };
    }

    static String cut(String text, int length) {
        return text.length() <= length ? text : text.substring(0, length);
    }

    static String fixedLength(String text, int length) {
        var cut = cut(text, length);
        return cut + " ".repeat(length - cut.length());
    }

    static Object temporal(Object value, Column column) {
        if (ValueOrder.kind(value) == column.kind()) {
            return value;
        }
        if (value instanceof String text) {
            return Values.conform(column, text);
        }
        throw Reason.NOT_CONVERTIBLE.of(ValueOrder.typeName(value), column.typeName());
    }

    /// The text as a value of the same kind as the example: a date, a time or a timestamp.
    static Object temporal(Object example, String text) {
        return convert(text, ValueOrder.typeName(example));
    }

    static Boolean trueFalse(Object value, Column column) {
        if (value instanceof Boolean choice) {
            return choice;
        }
        if (value instanceof String text && ("true".equalsIgnoreCase(text.strip()) || "false".equalsIgnoreCase(text.strip()))) {
            return Boolean.valueOf(text.strip());
        }
        throw Reason.INVALID_TEXT_FOR_TYPE.of(column.typeName());
    }
}
