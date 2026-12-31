package airhacks.zdb.query.control;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import airhacks.zdb.query.control.Expression.And;
import airhacks.zdb.query.control.Expression.Arithmetic;
import airhacks.zdb.query.control.Expression.Between;
import airhacks.zdb.query.control.Expression.Call;
import airhacks.zdb.query.control.Expression.Case;
import airhacks.zdb.query.control.Expression.Cast;
import airhacks.zdb.query.control.Expression.Column;
import airhacks.zdb.query.control.Expression.Comparison;
import airhacks.zdb.query.control.Expression.Exists;
import airhacks.zdb.query.control.Expression.InList;
import airhacks.zdb.query.control.Expression.InQuestion;
import airhacks.zdb.query.control.Expression.IsNull;
import airhacks.zdb.query.control.Expression.Like;
import airhacks.zdb.query.control.Expression.Literal;
import airhacks.zdb.query.control.Expression.Negation;
import airhacks.zdb.query.control.Expression.Not;
import airhacks.zdb.query.control.Expression.Or;
import airhacks.zdb.query.control.Expression.Parameter;
import airhacks.zdb.query.control.Expression.RowNumber;
import airhacks.zdb.query.control.Expression.Scalar;
import airhacks.zdb.query.control.Expression.Star;
import airhacks.zdb.query.control.Expression.Total;
import airhacks.zdb.query.control.Expression.When;
import airhacks.zdb.query.control.Lexer.Token;
import airhacks.zdb.query.control.Lexer.Type;
import airhacks.zdb.query.control.Question.Arranged;
import airhacks.zdb.query.control.Question.Combination;
import airhacks.zdb.query.control.Question.Derived;
import airhacks.zdb.query.control.Question.Item;
import airhacks.zdb.query.control.Question.Join;
import airhacks.zdb.query.control.Question.Order;
import airhacks.zdb.query.control.Question.Select;
import airhacks.zdb.query.control.Question.Source;
import airhacks.zdb.query.control.Question.TableSource;
import airhacks.zdb.query.control.Question.Values;
import airhacks.zdb.schema.control.Rejection;
import airhacks.zdb.schema.control.Rejection.Reason;

/// Reads the text of a question, a condition or a computed value.
public class QuestionReader {

    static final Set<String> NOT_AN_ALIAS = Set.of("WHERE", "GROUP", "ORDER", "HAVING", "UNION", "EXCEPT", "INTERSECT",
            "JOIN", "INNER", "LEFT", "RIGHT", "FULL", "CROSS", "NATURAL", "ON", "FETCH", "OFFSET", "FOR", "WITH", "FROM",
            "SET", "AS", "USING");
    static final Set<String> TOTALS = Set.of("COUNT", "SUM", "AVG", "MIN", "MAX");
    static final Set<String> COMPARISONS = Set.of("=", "<>", "!=", "<", "<=", ">", ">=");
    static final Set<String> CHANGES = Set.of("INSERT", "UPDATE", "DELETE", "TRUNCATE", "CREATE", "DROP", "ALTER", "RENAME",
            "LOCK", "SET", "DECLARE");
    static final Set<String> NOW = Set.of("CURRENT_DATE", "CURRENT_TIME", "CURRENT_TIMESTAMP", "CURRENT_USER", "USER", "SESSION_USER");
    static final String HINT_INDEX = "index";
    static final String HINT_CONSTRAINT = "constraint";
    static final String HINT_JOIN_ORDER = "joinOrder";
    static final String HINT_KEYS = "constraint, index, joinOrder, joinStrategy, hashInitialCapacity, hashLoadFactor, hashMaxCapacity, bulkFetch";

    List<Token> tokens;
    int position;
    int parameters;

    QuestionReader(String text) {
        this.tokens = Lexer.tokens(text);
    }

    public static QuestionReader of(String text) {
        return new QuestionReader(text);
    }

    /// The number of parameters read so far.
    public int parameters() {
        return this.parameters;
    }

    /// Reads a whole statement that must be a question.
    public Question wholeQuestion() {
        if (CHANGES.stream().anyMatch(this::sees)) {
            throw Reason.NOT_A_QUESTION.of();
        }
        var question = question();
        expectEnd();
        return question;
    }

    /// Reads a whole text that must be one condition or computed value.
    public Expression wholeExpression() {
        var expression = expression();
        expectEnd();
        return expression;
    }

    /// Reads the statement that defined a view and gives the question the view stands for, under the name the question uses.
    public Derived viewSource(String exposedName) {
        expect("CREATE", "VIEW");
        identifier();
        if (accept(".")) {
            identifier();
        }
        var columnNames = accept("(") ? columnNames() : List.<String>of();
        expect("AS");
        var question = question();
        expectEnd();
        return new Derived(question, exposedName, columnNames);
    }

    Token peek() {
        return this.tokens.get(this.position);
    }

    Token peek(int ahead) {
        return this.tokens.get(Math.min(this.position + ahead, this.tokens.size() - 1));
    }

    public boolean sees(String keyword) {
        return peek().is(keyword);
    }

    public boolean sees(String first, String second) {
        return peek().is(first) && peek(1).is(second);
    }

    public boolean accept(String... keywords) {
        for (var index = 0; index < keywords.length; index++) {
            if (!peek(index).is(keywords[index])) {
                return false;
            }
        }
        this.position += keywords.length;
        return true;
    }

    public void expect(String... keywords) {
        for (var keyword : keywords) {
            if (!accept(keyword)) {
                throw syntax();
            }
        }
    }

    public void expectEnd() {
        if (peek().type() != Type.END) {
            throw syntax();
        }
    }

    Rejection syntax() {
        return Reason.SYNTAX.of("Encountered \"%s\" at line 1, column %d".formatted(peek().text(), peek().offset() + 1));
    }

    public String identifier() {
        var token = peek();
        if (token.type() != Type.WORD && token.type() != Type.QUOTED) {
            throw syntax();
        }
        this.position++;
        return token.type() == Type.QUOTED ? token.text() : token.text().toUpperCase(Locale.ROOT);
    }

    boolean seesAlias() {
        var token = peek();
        return token.type() == Type.QUOTED
                || (token.type() == Type.WORD && !NOT_AN_ALIAS.contains(token.text().toUpperCase(Locale.ROOT)));
    }

    public String optionalAlias() {
        if (accept("AS")) {
            return identifier();
        }
        return seesAlias() ? identifier() : null;
    }

    public Question question() {
        var question = combination();
        var orders = accept("ORDER", "BY") ? orders() : List.<Order>of();
        var skip = accept("OFFSET") ? rowCount() : null;
        var limit = accept("FETCH") ? limit() : null;
        var marking = marking();
        if (accept("WITH")) {
            identifier();
        }
        var arranged = new Arranged(question, orders, skip, limit, marking);
        return arranged.arrangesNothing() ? question : arranged;
    }

    Expression rowCount() {
        var count = signed();
        if (!accept("ROWS")) {
            expect("ROW");
        }
        return count;
    }

    Expression limit() {
        if (!accept("FIRST")) {
            expect("NEXT");
        }
        var count = sees("ROW") || sees("ROWS") ? new Literal(1L) : primary();
        if (!accept("ROWS")) {
            expect("ROW");
        }
        expect("ONLY");
        return count;
    }

    boolean marking() {
        if (!accept("FOR")) {
            return false;
        }
        if (accept("READ", "ONLY") || accept("FETCH", "ONLY")) {
            return false;
        }
        expect("UPDATE");
        if (accept("OF")) {
            do {
                identifier();
            } while (accept(","));
        }
        return true;
    }

    List<Order> orders() {
        var orders = new ArrayList<Order>();
        do {
            orders.add(order());
        } while (accept(","));
        return orders;
    }

    Order order() {
        var expression = expression();
        var descending = accept("DESC");
        if (!descending) {
            accept("ASC");
        }
        Boolean missingFirst = null;
        if (accept("NULLS")) {
            missingFirst = accept("FIRST");
            if (!missingFirst) {
                expect("LAST");
            }
        }
        return new Order(expression, descending, missingFirst);
    }

    Question combination() {
        var left = intersection();
        while (sees("UNION") || sees("EXCEPT")) {
            var operator = identifier();
            var all = all();
            left = new Combination(operator, all, left, intersection());
        }
        return left;
    }

    Question intersection() {
        var left = simpleQuestion();
        while (accept("INTERSECT")) {
            var all = all();
            left = new Combination("INTERSECT", all, left, simpleQuestion());
        }
        return left;
    }

    boolean all() {
        var all = accept("ALL");
        if (!all) {
            accept("DISTINCT");
        }
        return all;
    }

    Question simpleQuestion() {
        if (accept("(")) {
            var question = question();
            expect(")");
            return question;
        }
        if (accept("VALUES")) {
            return values();
        }
        expect("SELECT");
        return select();
    }

    Values values() {
        var rows = new ArrayList<List<Expression>>();
        do {
            rows.add(valueRow());
        } while (accept(","));
        return new Values(rows);
    }

    List<Expression> valueRow() {
        if (!accept("(")) {
            return List.of(expression());
        }
        var values = expressions();
        expect(")");
        return values;
    }

    List<Expression> expressions() {
        var expressions = new ArrayList<Expression>();
        do {
            expressions.add(expression());
        } while (accept(","));
        return expressions;
    }

    Select select() {
        var distinct = accept("DISTINCT");
        if (!distinct) {
            accept("ALL");
        }
        var items = new ArrayList<Item>();
        do {
            items.add(item());
        } while (accept(","));
        expect("FROM");
        joinOrderHint();
        var sources = new ArrayList<Source>();
        do {
            sources.add(source());
        } while (accept(","));
        var condition = accept("WHERE") ? expression() : null;
        var groups = accept("GROUP", "BY") ? expressions() : List.<Expression>of();
        var groupCondition = accept("HAVING") ? expression() : null;
        return new Select(distinct, items, sources, condition, groups, groupCondition);
    }

    Item item() {
        if (accept("*")) {
            return new Item(new Star(null), null);
        }
        if (peek(1).is(".") && peek(2).is("*")) {
            var qualifier = identifier();
            expect(".", "*");
            return new Item(new Star(qualifier), null);
        }
        var expression = expression();
        return new Item(expression, optionalAlias());
    }

    /// The join order of a question always follows its text, so a hint that fixes it only has to be well formed.
    void joinOrderHint() {
        if (peek().type() != Type.HINT) {
            return;
        }
        var hint = this.tokens.get(this.position++).text();
        var key = hint.contains("=") ? hint.substring(0, hint.indexOf('=')).strip() : hint;
        if (!HINT_JOIN_ORDER.equals(key)) {
            throw Reason.INVALID_HINT.of(key, HINT_KEYS);
        }
    }

    Source source() {
        var left = simpleSource();
        while (true) {
            if (accept("CROSS", "JOIN")) {
                left = new Join("CROSS", left, simpleSource(), null);
            } else if (seesJoin()) {
                left = join(left);
            } else {
                return left;
            }
        }
    }

    boolean seesJoin() {
        return sees("JOIN") || sees("INNER") || sees("LEFT") || sees("RIGHT");
    }

    Source join(Source left) {
        var kind = sees("JOIN") ? "INNER" : identifier();
        accept("OUTER");
        expect("JOIN");
        var right = simpleSource();
        expect("ON");
        return new Join(kind, left, right, expression());
    }

    Source simpleSource() {
        if (!accept("(")) {
            return tableSource();
        }
        if (!sees("SELECT") && !sees("VALUES") && !sees("(")) {
            var source = source();
            expect(")");
            return source;
        }
        var question = question();
        expect(")");
        var alias = optionalAlias();
        var columnNames = accept("(") ? columnNames() : List.<String>of();
        return new Derived(question, alias, columnNames);
    }

    public List<String> columnNames() {
        var names = new ArrayList<String>();
        do {
            names.add(identifier());
        } while (accept(","));
        expect(")");
        return names;
    }

    TableSource tableSource() {
        var first = identifier();
        var schema = accept(".") ? first : null;
        var name = schema == null ? first : identifier();
        var index = indexHint();
        var alias = optionalAlias();
        return new TableSource(schema, name, alias, index == null ? indexHint() : index);
    }

    String indexHint() {
        if (peek().type() != Type.HINT) {
            return null;
        }
        var hint = this.tokens.get(this.position++).text();
        var separator = hint.indexOf('=');
        var key = separator < 0 ? hint : hint.substring(0, separator).strip();
        if (!HINT_INDEX.equals(key) && !HINT_CONSTRAINT.equals(key)) {
            throw Reason.INVALID_HINT.of(key, HINT_KEYS);
        }
        var value = hint.substring(separator + 1).strip();
        return "null".equalsIgnoreCase(value) ? null : value.toUpperCase(Locale.ROOT);
    }

    public Expression expression() {
        var left = conjunction();
        while (accept("OR")) {
            left = new Or(left, conjunction());
        }
        return left;
    }

    Expression conjunction() {
        var left = negation();
        while (accept("AND")) {
            left = new And(left, negation());
        }
        return left;
    }

    Expression negation() {
        return accept("NOT") ? new Not(negation()) : predicate();
    }

    Expression predicate() {
        if (accept("EXISTS")) {
            expect("(");
            var question = question();
            expect(")");
            return new Exists(question);
        }
        var left = sum();
        if (peek().type() == Type.SYMBOL && COMPARISONS.contains(peek().text())) {
            var operator = this.tokens.get(this.position++).text();
            if (sees("ALL") || sees("ANY") || sees("SOME")) {
                throw Reason.NOT_IMPLEMENTED.of("a comparison with " + peek().text().toUpperCase(Locale.ROOT));
            }
            return new Comparison("!=".equals(operator) ? "<>" : operator, left, sum());
        }
        if (accept("IS")) {
            var negated = accept("NOT");
            expect("NULL");
            return new IsNull(left, negated);
        }
        var negated = accept("NOT");
        if (accept("BETWEEN")) {
            var low = sum();
            expect("AND");
            return new Between(left, low, sum(), negated);
        }
        if (accept("LIKE")) {
            var pattern = sum();
            var escape = accept("ESCAPE") ? sum() : null;
            return new Like(left, pattern, escape, negated);
        }
        if (accept("IN")) {
            return membership(left, negated);
        }
        if (negated) {
            throw syntax();
        }
        return left;
    }

    Expression membership(Expression operand, boolean negated) {
        expect("(");
        if (sees("SELECT") || sees("VALUES")) {
            var question = question();
            expect(")");
            return new InQuestion(operand, question, negated);
        }
        var candidates = expressions();
        expect(")");
        return new InList(operand, candidates, negated);
    }

    Expression sum() {
        var left = product();
        while (sees("+") || sees("-") || sees("||")) {
            var operator = this.tokens.get(this.position++).text();
            left = new Arithmetic(operator, left, product());
        }
        return left;
    }

    Expression product() {
        var left = signed();
        while (sees("*") || sees("/")) {
            var operator = this.tokens.get(this.position++).text();
            left = new Arithmetic(operator, left, signed());
        }
        return left;
    }

    Expression signed() {
        if (accept("-")) {
            return negative(signed());
        }
        accept("+");
        return primary();
    }

    static Expression negative(Expression operand) {
        return switch (operand) {
            case Literal(Long whole) -> new Literal(-whole);
            case Literal(BigDecimal decimal) -> new Literal(decimal.negate());
            case Literal(Double floating) -> new Literal(-floating);
            default -> new Negation(operand);
        };
    }

    Expression primary() {
        var token = peek();
        return switch (token.type()) {
            case NUMBER -> number(this.tokens.get(this.position++).text());
            case TEXT -> new Literal(this.tokens.get(this.position++).text());
            case PARAMETER -> parameter();
            case QUOTED -> column();
            case WORD -> word();
            case SYMBOL -> parenthesized();
            default -> throw syntax();
        };
    }

    Expression parameter() {
        this.position++;
        return new Parameter(this.parameters++);
    }

    static Expression number(String text) {
        if (text.contains("E") || text.contains("e")) {
            return new Literal(Double.valueOf(text));
        }
        if (text.contains(".")) {
            return new Literal(new BigDecimal(text));
        }
        var whole = new BigInteger(text);
        return new Literal(whole.bitLength() < Long.SIZE ? (Object) whole.longValue() : new BigDecimal(whole));
    }

    Expression parenthesized() {
        expect("(");
        if (sees("SELECT") || sees("VALUES")) {
            var question = question();
            expect(")");
            return new Scalar(question);
        }
        var expression = expression();
        expect(")");
        return expression;
    }

    Expression word() {
        if (accept("NULL")) {
            return new Literal(null);
        }
        if (accept("TRUE")) {
            return new Literal(true);
        }
        if (accept("FALSE")) {
            return new Literal(false);
        }
        if (accept("CASE")) {
            return caseExpression();
        }
        if (accept("CAST")) {
            return cast();
        }
        if (accept("CURRENT")) {
            return new Call("CURRENT_" + identifier(), List.of());
        }
        if (NOW.contains(peek().text().toUpperCase(Locale.ROOT)) && !peek(1).is("(")) {
            return new Call(identifier(), List.of());
        }
        if (peek(1).is("(")) {
            return call();
        }
        return column();
    }

    Expression column() {
        var first = identifier();
        if (!accept(".")) {
            return new Column(null, first);
        }
        var second = identifier();
        return accept(".") ? new Column(second, identifier()) : new Column(first, second);
    }

    Expression call() {
        var name = identifier();
        expect("(");
        if (TOTALS.contains(name)) {
            return total(name);
        }
        if ("ROW_NUMBER".equals(name)) {
            expect(")", "OVER", "(", ")");
            return new RowNumber();
        }
        if ("TRIM".equals(name)) {
            return trim();
        }
        var arguments = sees(")") ? List.<Expression>of() : expressions();
        expect(")");
        return new Call(name, arguments);
    }

    Expression total(String name) {
        if ("COUNT".equals(name) && accept("*")) {
            expect(")");
            return new Total(name, null, false);
        }
        var distinct = accept("DISTINCT");
        if (!distinct) {
            accept("ALL");
        }
        var argument = expression();
        expect(")");
        return new Total(name, argument, distinct);
    }

    /// TRIM names the side and the character before the text: `TRIM(LEADING 'x' FROM text)`.
    Expression trim() {
        var side = sees("LEADING") || sees("TRAILING") || sees("BOTH") ? identifier() : "BOTH";
        var first = sees("FROM") ? null : expression();
        if (!accept("FROM")) {
            expect(")");
            return new Call("TRIM", List.of(new Literal(side), new Literal(" "), first));
        }
        var text = expression();
        expect(")");
        return new Call("TRIM", List.of(new Literal(side), first == null ? new Literal(" ") : first, text));
    }

    Expression cast() {
        expect("(");
        var operand = expression();
        expect("AS");
        var type = new StringBuilder(identifier());
        while (peek().type() == Type.WORD) {
            type.append(' ').append(identifier());
        }
        if (accept("(")) {
            type.append('(').append(this.tokens.get(this.position++).text());
            if (accept(",")) {
                type.append(',').append(this.tokens.get(this.position++).text());
            }
            expect(")");
            type.append(')');
        }
        expect(")");
        return new Cast(operand, type.toString());
    }

    Expression caseExpression() {
        var subject = sees("WHEN") ? null : expression();
        var whens = new ArrayList<When>();
        while (accept("WHEN")) {
            var condition = expression();
            expect("THEN");
            whens.add(new When(subject == null ? condition : new Comparison("=", subject, condition), expression()));
        }
        var otherwise = accept("ELSE") ? expression() : new Literal(null);
        expect("END");
        return new Case(whens, otherwise);
    }
}
