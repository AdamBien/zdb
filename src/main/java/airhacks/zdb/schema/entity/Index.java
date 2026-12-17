package airhacks.zdb.schema.entity;

import java.util.List;

public record Index(String id, String name, List<String> columns, boolean noSharedValues) {

    public static Index of(String name, List<String> columns, boolean noSharedValues) {
        return new Index(Table.newId(), name, columns, noSharedValues);
    }

    public Index renamed(String newName) {
        return new Index(this.id, newName, this.columns, this.noSharedValues);
    }

    public Index withRenamedColumn(String oldName, String newName) {
        return new Index(this.id, this.name, Table.replaced(this.columns, oldName, newName), this.noSharedValues);
    }
}
