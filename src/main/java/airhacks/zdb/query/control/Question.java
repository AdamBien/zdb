package airhacks.zdb.query.control;

import java.util.List;

/// A question as the reader understood it.
public sealed interface Question {

    record Item(Expression expression, String alias) {
    }

    record Order(Expression expression, boolean descending, Boolean missingFirst) {
    }

    sealed interface Source {
    }

    /// `index` is the index a hint names, or null.
    record TableSource(String schema, String name, String alias, String index) implements Source {

        String exposedName() {
            return this.alias != null ? this.alias : this.name;
        }
    }

    record Derived(Question question, String alias, List<String> columnNames) implements Source {
    }

    /// `kind` is one of INNER, LEFT, RIGHT and CROSS.
    record Join(String kind, Source left, Source right, Expression condition) implements Source {
    }

    record Select(boolean distinct, List<Item> items, List<Source> sources, Expression condition, List<Expression> groups,
            Expression groupCondition) implements Question {
    }

    record Values(List<List<Expression>> rows) implements Question {
    }

    /// `operator` is one of UNION, EXCEPT and INTERSECT.
    record Combination(String operator, boolean all, Question left, Question right) implements Question {
    }

    /// A question with what follows its rows: an order, rows to skip, a limit, and the mark for a later change.
    record Arranged(Question question, List<Order> orders, Expression skip, Expression limit, boolean marking)
            implements Question {

        boolean arrangesNothing() {
            return this.orders.isEmpty() && this.skip == null && this.limit == null && !this.marking;
        }
    }
}
