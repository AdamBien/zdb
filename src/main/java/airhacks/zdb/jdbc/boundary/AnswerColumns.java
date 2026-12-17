package airhacks.zdb.jdbc.boundary;

import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.List;
import airhacks.zdb.jdbc.control.Conversion;
import airhacks.zdb.jdbc.control.Failure;
import airhacks.zdb.schema.entity.Column.Kind;

/// What the platform asks about the columns of an answer: the name and the kind of value of each.
/// Each public method answers the call of the same name of the platform's interface.
public record AnswerColumns(List<String> names, List<Kind> kinds) {

    int index(int column) throws SQLException {
        if (column < 1 || column > this.names.size()) {
            throw Failure.COLUMN_OUT_OF_RANGE.of(column, this.names.size());
        }
        return column - 1;
    }

    public int getColumnCount() {
        return this.names.size();
    }

    public String getColumnName(int column) throws SQLException {
        return this.names.get(index(column));
    }

    public String getColumnLabel(int column) throws SQLException {
        return getColumnName(column);
    }

    public int getColumnType(int column) throws SQLException {
        return Conversion.typeOf(this.kinds.get(index(column)));
    }

    public String getColumnTypeName(int column) throws SQLException {
        return Conversion.typeNameOf(this.kinds.get(index(column)));
    }

    /// An answer does not say whether a column takes a missing value.
    public int isNullable(int column) throws SQLException {
        index(column);
        return ResultSetMetaData.columnNullableUnknown;
    }
}
