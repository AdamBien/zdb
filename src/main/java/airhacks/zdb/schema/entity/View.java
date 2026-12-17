package airhacks.zdb.schema.entity;

import java.util.List;

public record View(String id, String name, String definition, List<String> reliesOn) {

    public static View of(String name, String definition, List<String> reliesOn) {
        return new View(Table.newId(), name, definition, reliesOn);
    }

    public boolean reliesOn(String qualifiedName) {
        return this.reliesOn.contains(qualifiedName);
    }
}
