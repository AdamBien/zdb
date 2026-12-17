package airhacks.zdb.schema.boundary;

import static airhacks.zdb.schema.Requirement.Rn.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import airhacks.zdb.schema.Requirement;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.schema.control.Rejection.Reason;
import airhacks.zdb.schema.control.StatementReader;
import airhacks.zdb.schema.control.StatementReader.Name;
import airhacks.zdb.schema.control.TableReader;
import airhacks.zdb.schema.entity.Index;
import airhacks.zdb.schema.entity.Sequence;
import airhacks.zdb.schema.entity.Synonym;
import airhacks.zdb.schema.entity.Table;
import airhacks.zdb.schema.entity.View;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// The statements of one application session that define, change and remove definitions.
/// The session ends with this object: its schema choice and its temporary tables go with it.
public class SchemaStatements {

    static final String TEMPORARY_SCHEMA = "SESSION";
    static final String TABLE_OR_VIEW = "Table/View";

    Definitions definitions;
    String currentSchema = Definitions.DEFAULT_SCHEMA;
    Map<String, Table> temporaryTables = new LinkedHashMap<>();

    public SchemaStatements(Definitions definitions) {
        this.definitions = definitions;
    }

    String schemaOf(Name name) {
        return name.schemaOr(this.currentSchema);
    }

    @Requirement({ R7_1, R7_5 })
    public void defineSchema(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("CREATE", "SCHEMA");
        var name = reader.identifier();
        reader.expectEnd();
        this.definitions.defineSchema(unit, name);
    }

    @Requirement({ R7_2, R7_3, R7_6 })
    public void switchSchema(String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("SET");
        reader.accept("CURRENT");
        reader.expect("SCHEMA");
        reader.accept("=");
        var name = reader.identifier();
        reader.expectEnd();
        this.currentSchema = this.definitions.schema(name).name();
    }

    @Requirement({ R7_4, R7_6, R7_7 })
    public void removeSchema(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("DROP", "SCHEMA");
        var name = reader.identifier();
        reader.expect("RESTRICT");
        reader.expectEnd();
        this.definitions.removeSchema(unit, name);
    }

    @Requirement({ R1_1, R1_2, R1_3, R1_4, R1_5, R1_6, R1_7, R1_8, R1_9, R11_1 })
    public void defineTable(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("CREATE", "TABLE");
        var name = reader.name();
        var table = TableReader.table(reader, schemaOf(name), name.name());
        reader.expectEnd();
        this.definitions.defineTable(unit, schemaOf(name), table);
    }

    @Requirement({ R2_1, R2_2, R2_3, R2_4, R2_5, R2_6, R2_7 })
    public void changeTable(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("ALTER", "TABLE");
        var name = reader.name();
        var schema = schemaOf(name);
        if (reader.accept("ADD")) {
            this.definitions.extendTable(unit, schema, name.name(), addition(reader, schema, name.name()));
        } else if (reader.accept("DROP")) {
            this.definitions.removeKeyOrConstraint(unit, schema, name.name(), removedName(reader));
        } else {
            reader.expect("ALTER");
            alterColumn(unit, reader, schema, name.name());
        }
        reader.expectEnd();
    }

    static Table addition(StatementReader reader, String schema, String tableName) {
        if (reader.sees("CONSTRAINT") || reader.sees("PRIMARY") || reader.sees("UNIQUE") || reader.sees("FOREIGN")
                || reader.sees("CHECK")) {
            return TableReader.keyOrConstraint(reader, schema, tableName);
        }
        reader.accept("COLUMN");
        return TableReader.column(reader, schema, tableName);
    }

    static String removedName(StatementReader reader) {
        if (reader.accept("PRIMARY", "KEY")) {
            return null;
        }
        if (!reader.accept("CONSTRAINT") && !reader.accept("FOREIGN", "KEY") && !reader.accept("UNIQUE")
                && !reader.accept("CHECK")) {
            throw reader.syntax();
        }
        return reader.name().name();
    }

    void alterColumn(UnitOfWork unit, StatementReader reader, String schema, String tableName) {
        reader.accept("COLUMN");
        var column = reader.identifier();
        if (reader.accept("SET", "DATA", "TYPE")) {
            this.definitions.changeType(unit, schema, tableName, column, TableReader.type(reader));
        } else if (reader.accept("NOT", "NULL")) {
            this.definitions.requireValue(unit, schema, tableName, column, true);
        } else if (reader.accept("NULL")) {
            this.definitions.requireValue(unit, schema, tableName, column, false);
        } else if (reader.accept("DROP", "DEFAULT")) {
            this.definitions.changeDefault(unit, schema, tableName, column, null);
        } else if (reader.accept("WITH", "DEFAULT") || reader.accept("DEFAULT")) {
            this.definitions.changeDefault(unit, schema, tableName, column, reader.literal());
        } else {
            throw reader.syntax();
        }
    }

    @Requirement({ R3_1, R3_2, R3_3 })
    public void renameTable(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("RENAME", "TABLE");
        var name = reader.name();
        reader.expect("TO");
        var newName = reader.identifier();
        reader.expectEnd();
        this.definitions.renameTable(unit, schemaOf(name), name.name(), newName);
    }

    @Requirement({ R3_1, R3_2, R3_3 })
    public void renameColumn(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("RENAME", "COLUMN");
        var first = reader.identifier();
        reader.expect(".");
        var second = reader.identifier();
        var table = reader.accept(".") ? new Name(first, second) : new Name(null, first);
        var column = table.isQualified() ? reader.identifier() : second;
        reader.expect("TO");
        var newName = reader.identifier();
        reader.expectEnd();
        this.definitions.renameColumn(unit, schemaOf(table), table.name(), column, newName);
    }

    @Requirement({ R3_1, R3_2, R3_3 })
    public void renameIndex(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("RENAME", "INDEX");
        var name = reader.name();
        reader.expect("TO");
        var newName = reader.identifier();
        reader.expectEnd();
        this.definitions.renameIndex(unit, schemaOf(name), name.name(), newName);
    }

    @Requirement({ R4_1, R4_2, R4_3, R9_2 })
    public void removeTable(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("DROP", "TABLE");
        var name = reader.name();
        reader.expectEnd();
        if (TEMPORARY_SCHEMA.equals(schemaOf(name))) {
            removeTemporaryTable(name.name());
            return;
        }
        this.definitions.removeTable(unit, schemaOf(name), name.name());
    }

    void removeTemporaryTable(String name) {
        if (this.temporaryTables.remove(name) == null) {
            throw Reason.NOTHING_TO_ACT_ON.of("DROP TABLE", name);
        }
    }

    @Requirement({ R5_1, R5_2, R5_3, R5_4 })
    public void defineIndex(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("CREATE");
        var noSharedValues = reader.accept("UNIQUE");
        reader.expect("INDEX");
        var name = reader.name();
        reader.expect("ON");
        var table = reader.name();
        var columns = reader.identifierList();
        reader.expectEnd();
        if (name.isQualified() && !name.schema().equals(schemaOf(table))) {
            throw Reason.INDEX_IN_OTHER_SCHEMA.of(name.name(), table.name());
        }
        this.definitions.defineIndex(unit, schemaOf(table), table.name(), Index.of(name.name(), columns, noSharedValues));
    }

    @Requirement({ R5_5, R5_6 })
    public void removeIndex(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("DROP", "INDEX");
        var name = reader.name();
        reader.expectEnd();
        this.definitions.removeIndex(unit, schemaOf(name), name.name());
    }

    @Requirement({ R6_1, R6_2, R6_3 })
    public void defineView(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("CREATE", "VIEW");
        var name = reader.name();
        if (reader.sees("(")) {
            reader.identifierList();
        }
        reader.expect("AS");
        var reliesOn = StatementReader.of(reader.remainder()).relations().stream().map(this::existingRelation).toList();
        this.definitions.defineView(unit, schemaOf(name), View.of(name.name(), statement.strip(), reliesOn));
    }

    String existingRelation(Name relation) {
        return this.definitions.relation(schemaOf(relation), relation.name(), relation.asTyped());
    }

    @Requirement({ R6_4, R6_5 })
    public void removeView(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("DROP", "VIEW");
        var name = reader.name();
        reader.expectEnd();
        this.definitions.removeView(unit, schemaOf(name), name.name());
    }

    @Requirement({ R8_1, R8_3 })
    public void defineSequence(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("CREATE", "SEQUENCE");
        var name = reader.name();
        var dataType = reader.accept("AS") ? TableReader.type(reader) : "INTEGER";
        var start = Long.valueOf(Integer.MIN_VALUE);
        var increment = 1L;
        var cycles = false;
        while (!reader.atEnd()) {
            if (reader.accept("START", "WITH")) {
                start = reader.number();
            } else if (reader.accept("INCREMENT", "BY")) {
                increment = reader.number();
            } else if (reader.accept("CYCLE")) {
                cycles = true;
            } else if (reader.accept("MAXVALUE") || reader.accept("MINVALUE")) {
                reader.number();
            } else {
                reader.expect("NO");
                reader.identifier();
            }
        }
        this.definitions.defineSequence(unit, schemaOf(name), Sequence.of(name.name(), dataType, start, increment, cycles));
    }

    @Requirement({ R8_4, R8_5 })
    public void removeSequence(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("DROP", "SEQUENCE");
        var name = reader.name();
        reader.expect("RESTRICT");
        reader.expectEnd();
        this.definitions.removeSequence(unit, schemaOf(name), name.name());
    }

    @Requirement({ R8_2, R8_3 })
    public void defineSynonym(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("CREATE", "SYNONYM");
        var name = reader.name();
        reader.expect("FOR");
        var target = reader.name();
        reader.expectEnd();
        this.definitions.defineSynonym(unit, schemaOf(name), Synonym.of(name.name(), schemaOf(target), target.name()));
    }

    @Requirement({ R8_4, R8_5 })
    public void removeSynonym(UnitOfWork unit, String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("DROP", "SYNONYM");
        var name = reader.name();
        reader.expectEnd();
        this.definitions.removeSynonym(unit, schemaOf(name), name.name());
    }

    @Requirement({ R9_1, R9_2 })
    public void declareTemporaryTable(String statement) {
        var reader = StatementReader.of(statement);
        reader.expect("DECLARE", "GLOBAL", "TEMPORARY", "TABLE");
        var name = reader.name();
        if (name.isQualified() && !TEMPORARY_SCHEMA.equals(name.schema())) {
            throw Reason.TEMPORARY_TABLE_SCHEMA.of();
        }
        var table = TableReader.table(reader, TEMPORARY_SCHEMA, name.name());
        temporaryTableOptions(reader);
        if (this.temporaryTables.containsKey(name.name())) {
            throw Reason.ALREADY_IN.of(TABLE_OR_VIEW, name.name(), "Schema", TEMPORARY_SCHEMA);
        }
        this.temporaryTables.put(name.name(), table);
    }

    static void temporaryTableOptions(StatementReader reader) {
        var notLogged = false;
        while (!reader.atEnd()) {
            if (reader.accept("NOT", "LOGGED")) {
                notLogged = true;
            } else if (reader.accept("ON", "COMMIT")) {
                if (!reader.accept("DELETE")) {
                    reader.expect("PRESERVE");
                }
                reader.expect("ROWS");
            } else {
                reader.expect("ON", "ROLLBACK", "DELETE", "ROWS");
            }
        }
        if (!notLogged) {
            throw reader.syntax();
        }
    }
}
