package airhacks.zdb.schema.control;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import airhacks.zdb.schema.control.Rejection.Reason;

public class StatementReader {

    public record Name(String schema, String name) {

        public boolean isQualified() {
            return this.schema != null;
        }

        public String schemaOr(String defaultSchema) {
            return isQualified() ? this.schema : defaultSchema;
        }

        public String asTyped() {
            return isQualified() ? this.schema + "." + this.name : this.name;
        }
    }

    record Token(String text, Type type, int offset) {

        enum Type {
            WORD, QUOTED, STRING, NUMBER, SYMBOL
        }

        boolean is(String keyword) {
            return this.type != Type.QUOTED && this.type != Type.STRING && this.text.equalsIgnoreCase(keyword);
        }

        String identifier() {
            return this.type == Type.QUOTED ? this.text : this.text.toUpperCase(Locale.ROOT);
        }
    }

    static Set<String> ALIAS_STOPPERS = Set.of("WHERE", "GROUP", "ORDER", "HAVING", "UNION", "EXCEPT", "INTERSECT",
            "JOIN", "INNER", "LEFT", "RIGHT", "FULL", "CROSS", "NATURAL", "ON", "FETCH", "OFFSET", "FOR", "WITH");

    String statement;
    List<Token> tokens = new ArrayList<>();
    int position;

    StatementReader(String statement) {
        this.statement = statement;
    }

    public static StatementReader of(String statement) {
        var reader = new StatementReader(statement);
        reader.tokenize();
        return reader;
    }

    void tokenize() {
        var offset = 0;
        while (offset < this.statement.length()) {
            offset = nextToken(offset);
        }
        if (!this.tokens.isEmpty() && this.tokens.getLast().is(";")) {
            this.tokens.removeLast();
        }
    }

    int nextToken(int offset) {
        var current = this.statement.charAt(offset);
        if (Character.isWhitespace(current)) {
            return offset + 1;
        }
        if (this.statement.startsWith("--", offset)) {
            var lineEnd = this.statement.indexOf('\n', offset);
            return lineEnd < 0 ? this.statement.length() : lineEnd;
        }
        if (current == '"') {
            return delimited(offset, '"', Token.Type.QUOTED);
        }
        if (current == '\'') {
            return delimited(offset, '\'', Token.Type.STRING);
        }
        if (Character.isLetter(current) || current == '_') {
            return run(offset, Token.Type.WORD);
        }
        if (Character.isDigit(current)) {
            return digits(offset);
        }
        this.tokens.add(new Token(String.valueOf(current), Token.Type.SYMBOL, offset));
        return offset + 1;
    }

    int run(int offset, Token.Type type) {
        var end = offset;
        while (end < this.statement.length() && isWordPart(this.statement.charAt(end))) {
            end++;
        }
        this.tokens.add(new Token(this.statement.substring(offset, end), type, offset));
        return end;
    }

    int digits(int offset) {
        var end = offset;
        while (end < this.statement.length() && Character.isDigit(this.statement.charAt(end))) {
            end++;
        }
        this.tokens.add(new Token(this.statement.substring(offset, end), Token.Type.NUMBER, offset));
        return end;
    }

    static boolean isWordPart(char character) {
        return Character.isLetterOrDigit(character) || character == '_';
    }

    int delimited(int offset, char delimiter, Token.Type type) {
        var end = this.statement.indexOf(delimiter, offset + 1);
        while (end >= 0 && end + 1 < this.statement.length() && this.statement.charAt(end + 1) == delimiter) {
            end = this.statement.indexOf(delimiter, end + 2);
        }
        if (end < 0) {
            throw Reason.SYNTAX.of("Encountered \"%s\" at line 1, column %d".formatted(delimiter, offset + 1));
        }
        var text = this.statement.substring(offset + 1, end);
        this.tokens.add(new Token(type == Token.Type.QUOTED ? text : "'" + text + "'", type, offset));
        return end + 1;
    }

    public boolean atEnd() {
        return this.position >= this.tokens.size();
    }

    Token peek() {
        return atEnd() ? null : this.tokens.get(this.position);
    }

    public boolean sees(String... keywords) {
        if (this.position + keywords.length > this.tokens.size()) {
            return false;
        }
        for (var index = 0; index < keywords.length; index++) {
            if (!this.tokens.get(this.position + index).is(keywords[index])) {
                return false;
            }
        }
        return true;
    }

    public boolean accept(String... keywords) {
        var seen = sees(keywords);
        if (seen) {
            this.position += keywords.length;
        }
        return seen;
    }

    public void expect(String... keywords) {
        for (var keyword : keywords) {
            if (!accept(keyword)) {
                throw syntax();
            }
        }
    }

    public void expectEnd() {
        if (!atEnd()) {
            throw syntax();
        }
    }

    public Rejection syntax() {
        var encountered = atEnd() ? "<EOF>" : peek().text();
        var column = atEnd() ? this.statement.length() + 1 : peek().offset() + 1;
        return Reason.SYNTAX.of("Encountered \"%s\" at line 1, column %d".formatted(encountered, column));
    }

    public String identifier() {
        var token = peek();
        if (token == null || (token.type() != Token.Type.WORD && token.type() != Token.Type.QUOTED)) {
            throw syntax();
        }
        this.position++;
        return token.identifier();
    }

    public Name name() {
        var first = identifier();
        return accept(".") ? new Name(first, identifier()) : new Name(null, first);
    }

    public List<String> identifierList() {
        expect("(");
        var identifiers = new ArrayList<String>();
        do {
            identifiers.add(identifier());
            if (!accept("ASC")) {
                accept("DESC");
            }
        } while (accept(","));
        expect(")");
        return List.copyOf(identifiers);
    }

    public String literal() {
        var sign = accept("-") ? "-" : "";
        if (atEnd()) {
            throw syntax();
        }
        return sign + this.tokens.get(this.position++).text();
    }

    public long number() {
        var text = literal();
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException _) {
            this.position--;
            throw syntax();
        }
    }

    public String parenthesized() {
        if (!sees("(")) {
            throw syntax();
        }
        var start = peek().offset();
        var depth = 0;
        while (!atEnd()) {
            var token = this.tokens.get(this.position++);
            depth += depthChange(token);
            if (depth == 0) {
                return this.statement.substring(start, token.offset() + 1);
            }
        }
        throw syntax();
    }

    static int depthChange(Token token) {
        if (token.is("(")) {
            return 1;
        }
        return token.is(")") ? -1 : 0;
    }

    public String remainder() {
        if (atEnd()) {
            throw syntax();
        }
        var start = peek().offset();
        var last = this.tokens.getLast();
        this.position = this.tokens.size();
        var end = last.type() == Token.Type.SYMBOL ? last.offset() + 1 : endOf(last);
        return this.statement.substring(start, end);
    }

    int endOf(Token token) {
        var raw = switch (token.type()) {
            case QUOTED -> token.text().length() + 2;
            default -> token.text().length();
        };
        return token.offset() + raw;
    }

    /// The tables and views a question reads: every name that follows FROM, JOIN or a comma of a FROM list.
    public List<Name> relations() {
        var relations = new ArrayList<Name>();
        while (!atEnd()) {
            if (accept("FROM")) {
                fromList(relations);
            } else if (accept("JOIN")) {
                relation(relations);
            } else {
                this.position++;
            }
        }
        return List.copyOf(relations);
    }

    void fromList(List<Name> relations) {
        do {
            relation(relations);
        } while (accept(","));
    }

    void relation(List<Name> relations) {
        if (sees("(")) {
            return;
        }
        relations.add(name());
        accept("AS");
        if (seesAlias()) {
            this.position++;
        }
    }

    boolean seesAlias() {
        var token = peek();
        return token != null && (token.type() == Token.Type.QUOTED
                || (token.type() == Token.Type.WORD && !ALIAS_STOPPERS.contains(token.text().toUpperCase(Locale.ROOT))));
    }
}
