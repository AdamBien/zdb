package airhacks.zdb.query.control;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import airhacks.zdb.schema.control.Rejection.Reason;

/// Splits the text of a statement into tokens. A comment is dropped unless it is a hint.
public class Lexer {

    public enum Type {
        WORD, QUOTED, TEXT, NUMBER, SYMBOL, PARAMETER, HINT, END
    }

    public record Token(Type type, String text, int offset) {

        boolean is(String keyword) {
            return (this.type == Type.WORD || this.type == Type.SYMBOL) && this.text.equalsIgnoreCase(keyword);
        }
    }

    static final String HINT_MARKER = "DERBY-PROPERTIES";
    static final Set<String> DOUBLE_SYMBOLS = Set.of("<>", "<=", ">=", "!=", "||");

    String statement;
    List<Token> tokens = new ArrayList<>();

    Lexer(String statement) {
        this.statement = statement;
    }

    public static List<Token> tokens(String statement) {
        var lexer = new Lexer(statement);
        var offset = 0;
        while (offset < statement.length()) {
            offset = lexer.next(offset);
        }
        if (!lexer.tokens.isEmpty() && lexer.tokens.getLast().is(";")) {
            lexer.tokens.removeLast();
        }
        lexer.tokens.add(new Token(Type.END, "<EOF>", statement.length()));
        return List.copyOf(lexer.tokens);
    }

    int next(int offset) {
        var current = this.statement.charAt(offset);
        if (Character.isWhitespace(current)) {
            return offset + 1;
        }
        if (this.statement.startsWith("--", offset)) {
            return comment(offset);
        }
        if (current == '"') {
            return delimited(offset, '"', Type.QUOTED);
        }
        if (current == '\'') {
            return delimited(offset, '\'', Type.TEXT);
        }
        if (Character.isLetter(current) || current == '_') {
            return word(offset);
        }
        if (Character.isDigit(current) || startsFraction(offset)) {
            return number(offset);
        }
        if (current == '?') {
            return add(Type.PARAMETER, "?", offset, offset + 1);
        }
        var end = offset + 2 <= this.statement.length() && DOUBLE_SYMBOLS.contains(this.statement.substring(offset, offset + 2))
                ? offset + 2 : offset + 1;
        return add(Type.SYMBOL, this.statement.substring(offset, end), offset, end);
    }

    boolean startsFraction(int offset) {
        return this.statement.charAt(offset) == '.' && offset + 1 < this.statement.length()
                && Character.isDigit(this.statement.charAt(offset + 1));
    }

    int add(Type type, String text, int offset, int end) {
        this.tokens.add(new Token(type, text, offset));
        return end;
    }

    int comment(int offset) {
        var lineEnd = this.statement.indexOf('\n', offset);
        var end = lineEnd < 0 ? this.statement.length() : lineEnd;
        var text = this.statement.substring(offset + 2, end).strip();
        if (text.startsWith(HINT_MARKER)) {
            add(Type.HINT, text.substring(HINT_MARKER.length()).strip(), offset, end);
        }
        return end;
    }

    int word(int offset) {
        var end = offset;
        while (end < this.statement.length() && isWordPart(this.statement.charAt(end))) {
            end++;
        }
        return add(Type.WORD, this.statement.substring(offset, end), offset, end);
    }

    static boolean isWordPart(char character) {
        return Character.isLetterOrDigit(character) || character == '_';
    }

    int number(int offset) {
        var end = digits(offset);
        if (end < this.statement.length() && this.statement.charAt(end) == '.') {
            end = digits(end + 1);
        }
        if (end < this.statement.length() && (this.statement.charAt(end) == 'E' || this.statement.charAt(end) == 'e')) {
            var exponent = end + 1;
            if (exponent < this.statement.length() && "+-".indexOf(this.statement.charAt(exponent)) >= 0) {
                exponent++;
            }
            end = digits(exponent);
        }
        return add(Type.NUMBER, this.statement.substring(offset, end), offset, end);
    }

    int digits(int offset) {
        var end = offset;
        while (end < this.statement.length() && Character.isDigit(this.statement.charAt(end))) {
            end++;
        }
        return end;
    }

    int delimited(int offset, char delimiter, Type type) {
        var end = this.statement.indexOf(delimiter, offset + 1);
        while (end >= 0 && end + 1 < this.statement.length() && this.statement.charAt(end + 1) == delimiter) {
            end = this.statement.indexOf(delimiter, end + 2);
        }
        if (end < 0) {
            throw Reason.SYNTAX.of("Encountered \"%s\" at line 1, column %d".formatted(delimiter, offset + 1));
        }
        var doubled = String.valueOf(delimiter).repeat(2);
        var text = this.statement.substring(offset + 1, end).replace(doubled, String.valueOf(delimiter));
        return add(type, text, offset, end + 1);
    }
}
