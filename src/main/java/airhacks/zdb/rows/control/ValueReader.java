package airhacks.zdb.rows.control;

import java.math.BigDecimal;
import java.math.BigInteger;
import airhacks.zdb.schema.control.Rejection.Reason;
import airhacks.zdb.schema.control.StatementReader;

/// Reads the values a statement states literally. Computed values belong to `query`.
public interface ValueReader {

    enum Marker {
        DEFAULT
    }

    Object DEFAULT = Marker.DEFAULT;
    String WHOLE_NUMBER = "-?\\d+";
    String DIGITS = "\\d+";

    /// One value that the statement ends with a comma, a parenthesis or a condition.
    static Object value(StatementReader reader) {
        var value = literal(reader);
        if (!endsValue(reader)) {
            throw computed(reader.remainder());
        }
        return value;
    }

    static Object literal(StatementReader reader) {
        if (reader.accept("NULL")) {
            return null;
        }
        if (reader.accept("DEFAULT")) {
            return DEFAULT;
        }
        if (reader.accept("TRUE")) {
            return true;
        }
        if (reader.accept("FALSE")) {
            return false;
        }
        var text = reader.literal();
        if (text.startsWith("'")) {
            return text.substring(1, text.length() - 1).replace("''", "'");
        }
        if (text.matches(WHOLE_NUMBER)) {
            return number(reader, text);
        }
        throw computed(text);
    }

    static Object number(StatementReader reader, String whole) {
        if (!reader.accept(".")) {
            return wholeNumber(whole);
        }
        var fraction = endsValue(reader) ? "0" : reader.literal();
        if (!fraction.matches(DIGITS)) {
            throw reader.syntax();
        }
        return new BigDecimal(whole + "." + fraction);
    }

    static Object wholeNumber(String text) {
        var number = new BigInteger(text);
        return number.bitLength() < Long.SIZE ? (Object) number.longValue() : new BigDecimal(number);
    }

    static boolean endsValue(StatementReader reader) {
        return reader.atEnd() || reader.sees(",") || reader.sees(")") || reader.sees("WHERE");
    }

    static RuntimeException computed(String text) {
        return Reason.NOT_IMPLEMENTED.of("computed value '%s'".formatted(text));
    }
}
