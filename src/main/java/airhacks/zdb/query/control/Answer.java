package airhacks.zdb.query.control;

import java.util.List;
import airhacks.zdb.schema.entity.Column.Kind;

/// What a question gives: the name and the kind of value of each column, then the rows.
/// The kind of a column is null when nothing in the question fixes it, as for a column of missing values.
public record Answer(List<Column> columns, List<List<Object>> rows) {

    public record Column(String name, Kind kind) {
    }

    public List<String> names() {
        return this.columns.stream().map(Column::name).toList();
    }

    public List<Kind> kinds() {
        return this.columns.stream().map(Column::kind).toList();
    }
}
