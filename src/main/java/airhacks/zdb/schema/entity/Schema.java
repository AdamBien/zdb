package airhacks.zdb.schema.entity;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class Schema {

    String id;
    String name;
    Map<String, Table> tables = new LinkedHashMap<>();
    Map<String, View> views = new LinkedHashMap<>();
    Map<String, Sequence> sequences = new LinkedHashMap<>();
    Map<String, Synonym> synonyms = new LinkedHashMap<>();

    public Schema(String name) {
        this.id = UUID.randomUUID().toString();
        this.name = name;
    }

    /// A schema that an earlier run of the application stored, under the id it had.
    public static Schema restored(String id, String name) {
        var schema = new Schema(name);
        schema.id = id;
        return schema;
    }

    public Schema copy() {
        var copy = new Schema(this.name);
        copy.id = this.id;
        copy.tables.putAll(this.tables);
        copy.views.putAll(this.views);
        copy.sequences.putAll(this.sequences);
        copy.synonyms.putAll(this.synonyms);
        return copy;
    }

    public String id() {
        return this.id;
    }

    public String name() {
        return this.name;
    }

    public Map<String, Table> tables() {
        return this.tables;
    }

    public Map<String, View> views() {
        return this.views;
    }

    public Map<String, Sequence> sequences() {
        return this.sequences;
    }

    public Map<String, Synonym> synonyms() {
        return this.synonyms;
    }

    public boolean isEmpty() {
        return this.tables.isEmpty() && this.views.isEmpty() && this.sequences.isEmpty() && this.synonyms.isEmpty();
    }

    public boolean holdsTableOrView(String relationName) {
        return this.tables.containsKey(relationName) || this.views.containsKey(relationName);
    }

    public boolean holds(String relationName) {
        return holdsTableOrView(relationName) || this.synonyms.containsKey(relationName);
    }

    public Optional<Table> tableWithIndex(String indexName) {
        return this.tables.values().stream().filter(table -> table.index(indexName).isPresent()).findFirst();
    }

    public Optional<View> viewRelyingOn(String relationName) {
        var qualifiedName = this.name + "." + relationName;
        return this.views.values().stream().filter(view -> view.reliesOn(qualifiedName)).findFirst();
    }

    public void keep(Table table) {
        this.tables.put(table.name(), table);
    }
}
