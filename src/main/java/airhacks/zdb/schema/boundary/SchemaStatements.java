package airhacks.zdb.schema.boundary;

import static airhacks.zdb.schema.Requirement.Rn.*;
import airhacks.zdb.schema.Requirement;
import airhacks.zdb.schema.control.Definitions;
import airhacks.zdb.schema.control.StatedDefinitions;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// The statements of one application session that define, change and remove definitions.
/// The session ends with this object: its schema choice and its temporary tables go with it.
public class SchemaStatements {

    StatedDefinitions stated;

    public SchemaStatements(Definitions definitions) {
        this.stated = new StatedDefinitions(definitions);
    }

    @Requirement({ R7_1, R7_5 })
    public void defineSchema(UnitOfWork unit, String statement) {
        this.stated.defineSchema(unit, statement);
    }

    @Requirement({ R7_2, R7_3, R7_6 })
    public void switchSchema(String statement) {
        this.stated.switchSchema(statement);
    }

    @Requirement({ R7_4, R7_6, R7_7 })
    public void removeSchema(UnitOfWork unit, String statement) {
        this.stated.removeSchema(unit, statement);
    }

    @Requirement({ R1_1, R1_2, R1_3, R1_4, R1_5, R1_6, R1_7, R1_8, R1_9, R11_1 })
    public void defineTable(UnitOfWork unit, String statement) {
        this.stated.defineTable(unit, statement);
    }

    @Requirement({ R2_1, R2_2, R2_3, R2_4, R2_5, R2_6, R2_7 })
    public void changeTable(UnitOfWork unit, String statement) {
        this.stated.changeTable(unit, statement);
    }

    @Requirement({ R3_1, R3_2, R3_3 })
    public void renameTable(UnitOfWork unit, String statement) {
        this.stated.renameTable(unit, statement);
    }

    @Requirement({ R3_1, R3_2, R3_3 })
    public void renameColumn(UnitOfWork unit, String statement) {
        this.stated.renameColumn(unit, statement);
    }

    @Requirement({ R3_1, R3_2, R3_3 })
    public void renameIndex(UnitOfWork unit, String statement) {
        this.stated.renameIndex(unit, statement);
    }

    @Requirement({ R4_1, R4_2, R4_3, R9_2 })
    public void removeTable(UnitOfWork unit, String statement) {
        this.stated.removeTable(unit, statement);
    }

    @Requirement({ R5_1, R5_2, R5_3, R5_4 })
    public void defineIndex(UnitOfWork unit, String statement) {
        this.stated.defineIndex(unit, statement);
    }

    @Requirement({ R5_5, R5_6 })
    public void removeIndex(UnitOfWork unit, String statement) {
        this.stated.removeIndex(unit, statement);
    }

    @Requirement({ R6_1, R6_2, R6_3 })
    public void defineView(UnitOfWork unit, String statement) {
        this.stated.defineView(unit, statement);
    }

    @Requirement({ R6_4, R6_5 })
    public void removeView(UnitOfWork unit, String statement) {
        this.stated.removeView(unit, statement);
    }

    @Requirement({ R8_1, R8_3 })
    public void defineSequence(UnitOfWork unit, String statement) {
        this.stated.defineSequence(unit, statement);
    }

    @Requirement({ R8_4, R8_5 })
    public void removeSequence(UnitOfWork unit, String statement) {
        this.stated.removeSequence(unit, statement);
    }

    @Requirement({ R8_2, R8_3 })
    public void defineSynonym(UnitOfWork unit, String statement) {
        this.stated.defineSynonym(unit, statement);
    }

    @Requirement({ R8_4, R8_5 })
    public void removeSynonym(UnitOfWork unit, String statement) {
        this.stated.removeSynonym(unit, statement);
    }

    @Requirement({ R9_1, R9_2 })
    public void declareTemporaryTable(String statement) {
        this.stated.declareTemporaryTable(statement);
    }
}
