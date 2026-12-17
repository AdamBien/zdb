package airhacks.zdb.schema.entity;

import java.util.List;

public record Key(String id, String name, Type type, List<String> columns) {

    public enum Type {
        PRIMARY('P'), UNIQUE('U');

        char code;

        Type(char code) {
            this.code = code;
        }

        public char code() {
            return this.code;
        }
    }

    public static Key of(String name, Type type, List<String> columns) {
        return new Key(Table.newId(), name, type, columns);
    }

    public boolean isPrimary() {
        return this.type == Type.PRIMARY;
    }

    public boolean covers(List<String> otherColumns) {
        return this.columns.equals(otherColumns);
    }

    public Key named(String newName) {
        return new Key(this.id, newName, this.type, this.columns);
    }

    public Key withRenamedColumn(String oldName, String newName) {
        return new Key(this.id, this.name, this.type, Table.replaced(this.columns, oldName, newName));
    }
}
