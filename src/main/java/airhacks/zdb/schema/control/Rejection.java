package airhacks.zdb.schema.control;

import java.text.MessageFormat;

public class Rejection extends RuntimeException {

    public enum Reason {
        SYNTAX("42X01", "Syntax error: {0}."),
        NOT_IMPLEMENTED("0A000", "Feature not implemented: {0}."),
        NO_SUCH_TYPE("42X94", "TYPE ''{0}'' does not exist."),
        INVALID_LENGTH("42X44", "Invalid length ''{0}'' in column specification."),
        ALREADY_IN("X0Y32", "{0} ''{1}'' already exists in {2} ''{3}''."),
        ALREADY_EXISTS("X0Y68", "{0} ''{1}'' already exists."),
        NO_SUCH_SCHEMA("42Y07", "Schema ''{0}'' does not exist"),
        SCHEMA_NOT_EMPTY("X0Y54", "Schema ''{0}'' cannot be dropped because it is not empty."),
        SCHEMA_NOT_DROPPABLE("42Y67", "Schema ''{0}'' cannot be dropped."),
        RESERVED_SCHEMA_NAME("42939", "An object cannot be created with the schema name ''{0}''."),
        NOT_ALLOWED_IN_SCHEMA("42X62", "''{0}'' is not allowed in the ''{1}'' schema."),
        NOTHING_TO_ACT_ON("42Y55", "''{0}'' cannot be performed on ''{1}'' because it does not exist."),
        NO_SUCH_RELATION("42X05", "Table/View ''{0}'' does not exist."),
        NO_SUCH_VIEW("X0X05", "Table/View ''{0}'' does not exist."),
        NO_SUCH_INDEX("42X65", "Index ''{0}'' does not exist."),
        NO_SUCH_COLUMN("42X14", "''{0}'' is not a column in table or VTI ''{1}''."),
        NO_SUCH_CONSTRAINT("42X86", "ALTER TABLE failed. There is no constraint ''{0}'' on table ''{1}''. "),
        DUPLICATE_COLUMN("42X12", "Column name ''{0}'' appears more than once in the CREATE TABLE statement.  "),
        DUPLICATE_CONSTRAINT("42X91", "Constraint name ''{0}'' appears more than once in the CREATE TABLE statement. "),
        SECOND_PRIMARY_KEY("42X90", "More than one primary key constraint specified for table ''{0}''."),
        CONSTRAINT_COLUMN_UNKNOWN("42X93", "Table ''{0}'' contains a constraint definition with column ''{1}'' which is not in the table."),
        KEY_COLUMN_NULLABLE("42831", "''{0}'' cannot be a column of a primary key or unique key because it can contain null values."),
        KEY_COLUMN_MUST_STAY_REQUIRED("42Z20", "Column ''{0}'' cannot be made nullable. It is part of a primary key or unique constraint, which cannot have any nullable columns."),
        TYPE_NOT_CHANGEABLE("42Z15", "Invalid type specified for column ''{0}''. The type of a column may not be changed.  "),
        REFERENCED_TABLE_MISSING("X0Y46", "Constraint ''{0}'' is invalid: referenced table {1} does not exist."),
        REFERENCED_KEY_MISSING("X0Y44", "Constraint ''{0}'' is invalid: there is no unique or primary key constraint on table ''{1}'' that matches the number and types of the columns in the foreign key."),
        REFERENCED_TABLE_WITHOUT_PRIMARY_KEY("X0Y41", "Constraint ''{0}'' is invalid because the referenced table {1} has no primary key.  Either add a primary key to {1} or explicitly specify the columns of a unique constraint that this foreign key references. "),
        VIEW_RELIES_ON_IT("X0Y23", "Operation ''{0}'' cannot be performed on object ''{1}'' because VIEW ''{2}'' is dependent on that object."),
        CONSTRAINT_RELIES_ON_IT("X0Y25", "Operation ''{0}'' cannot be performed on object ''{1}'' because {2} ''{3}'' is dependent on that object."),
        INDEX_IN_OTHER_SCHEMA("X0Y26", "Index ''{0}'' is required to be in the same schema as table ''{1}''."),
        NULL_NOT_ALLOWED("23502", "Column ''{0}''  cannot accept a NULL value."),
        FOREIGN_KEY_VIOLATED("23503", "{2} on table ''{1}'' caused a violation of foreign key constraint ''{0}'' for key {3}.  The statement has been rolled back."),
        DUPLICATE_KEY("23505", "The statement was aborted because it would have caused a duplicate key value in a unique or primary key constraint or unique index identified by ''{0}'' defined on ''{1}''."),
        TRUNCATION("22001", "A truncation error was encountered trying to shrink {0} ''{1}'' to length {2}."),
        OUT_OF_RANGE("22003", "The resulting value is outside the range for the data type {0}."),
        INVALID_DATE_TIME("22007", "The syntax of the string representation of a date/time value is incorrect."),
        INCOMPATIBLE_TYPES("42821", "Columns of type ''{0}'' cannot hold values of type ''{1}''. "),
        VALUE_COUNT_MISMATCH("42802", "The number of values assigned is not the same as the number of specified or implied columns."),
        DUPLICATE_COLUMN_IN_LIST("42X13", "Column name ''{0}'' appears more than once times in the column list of an INSERT statement. "),
        VIEW_NOT_UPDATABLE("42Y24", "View ''{0}'' is not updatable. (Views are currently not updatable.) "),
        BUILT_IN_TABLE("42Y25", "''{0}'' is a system table.  Users are not allowed to modify the contents of this table."),
        AUTOMATIC_NUMBER_GIVEN("42Z23", "Attempt to modify an identity column ''{0}''. "),
        TABLE_TO_EMPTY_IS_REFERENCED("XCL48", " TRUNCATE TABLE is not permitted on ''{0}'' because unique/primary key constraints on this table are referenced by enabled foreign key constraints from other tables. "),
        TEMPORARY_TABLE_SCHEMA("428EK", "The qualifier for a declared global temporary table name must be SESSION.");

        String sqlState;
        String text;

        Reason(String sqlState, String text) {
            this.sqlState = sqlState;
            this.text = text;
        }

        public Rejection of(Object... arguments) {
            return new Rejection(this, MessageFormat.format(this.text, arguments));
        }
    }

    Reason reason;

    Rejection(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason reason() {
        return this.reason;
    }

    public String sqlState() {
        return this.reason.sqlState;
    }

    @Override
    public String toString() {
        return "ERROR %s: %s".formatted(sqlState(), getMessage());
    }
}
