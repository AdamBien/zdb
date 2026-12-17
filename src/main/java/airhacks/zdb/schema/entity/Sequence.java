package airhacks.zdb.schema.entity;

public record Sequence(String id, String name, String dataType, long start, long increment, boolean cycles) {

    public static Sequence of(String name, String dataType, long start, long increment, boolean cycles) {
        return new Sequence(Table.newId(), name, dataType, start, increment, cycles);
    }
}
