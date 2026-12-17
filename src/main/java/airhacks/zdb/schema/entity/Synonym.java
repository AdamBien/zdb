package airhacks.zdb.schema.entity;

public record Synonym(String id, String name, String targetSchema, String targetName) {

    public static Synonym of(String name, String targetSchema, String targetName) {
        return new Synonym(Table.newId(), name, targetSchema, targetName);
    }

    public String target() {
        return "\"%s\".\"%s\"".formatted(this.targetSchema, this.targetName);
    }
}
