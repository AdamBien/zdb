package airhacks.zdb.schema.entity;

import java.util.List;

public record Constraint(String id, String name, Type type, List<String> columns, String referencedSchema,
        String referencedTable, List<String> referencedColumns, RemovalRule removalRule, String check) {

    public enum Type {
        FOREIGN_KEY('F'), CHECK('C');

        char code;

        Type(char code) {
            this.code = code;
        }

        public char code() {
            return this.code;
        }
    }

    public enum RemovalRule {
        NO_ACTION('R'), RESTRICT('S'), CASCADE('C'), SET_NULL('U');

        char code;

        RemovalRule(char code) {
            this.code = code;
        }

        public char code() {
            return this.code;
        }
    }

    public static Constraint foreignKey(String name, List<String> columns, String referencedSchema,
            String referencedTable, List<String> referencedColumns, RemovalRule rule) {
        return new Constraint(Table.newId(), name, Type.FOREIGN_KEY, columns, referencedSchema, referencedTable,
                referencedColumns, rule, null);
    }

    public static Constraint check(String name, String definition) {
        return new Constraint(Table.newId(), name, Type.CHECK, List.of(), null, null, List.of(), null, definition);
    }

    public boolean isForeignKey() {
        return this.type == Type.FOREIGN_KEY;
    }

    public boolean pointsTo(String schema, String table) {
        return isForeignKey() && schema.equals(this.referencedSchema) && table.equals(this.referencedTable);
    }

    public Constraint named(String newName) {
        return new Constraint(this.id, newName, this.type, this.columns, this.referencedSchema, this.referencedTable,
                this.referencedColumns, this.removalRule, this.check);
    }

    public Constraint pointingTo(String schema, String table, List<String> keyColumns) {
        return new Constraint(this.id, this.name, this.type, this.columns, schema, table, keyColumns,
                this.removalRule, this.check);
    }

    public Constraint withRenamedColumn(String oldName, String newName) {
        return new Constraint(this.id, this.name, this.type, Table.replaced(this.columns, oldName, newName),
                this.referencedSchema, this.referencedTable, this.referencedColumns, this.removalRule, this.check);
    }
}
