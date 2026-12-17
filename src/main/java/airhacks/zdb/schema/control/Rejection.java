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
        DIVISION_BY_ZERO("22012", "Attempt to divide by zero."),
        NO_SUCH_COLUMN_IN_QUESTION("42X04", "Column ''{0}'' is either not in any table in the FROM list or appears within a join specification and is outside the scope of the join specification or appears in a HAVING clause and is not in the GROUP BY list. If this is a CREATE or ALTER TABLE  statement then ''{0}'' is not a column in the target table."),
        AMBIGUOUS_COLUMN("42X03", "Column name ''{0}'' is in more than one table in the FROM list."),
        NO_SUCH_FUNCTION("42Y03", "''{0}'' is not recognized as a function or procedure."),
        NOT_GROUPED("42Y30", "The SELECT list of a grouped query contains at least one invalid expression. If a SELECT list has a GROUP BY, the list may only contain valid grouping expressions and valid aggregate expressions.  "),
        NOT_A_TOTAL("42Y35", "Column reference ''{0}'' is invalid. When the SELECT list contains at least one aggregate then all entries must be valid aggregate expressions.  "),
        COLUMN_COUNT_DIFFERS("42X58", "The number of columns on the left and right sides of the {0} must be the same."),
        MORE_THAN_ONE_ROW("21000", "Scalar subquery is only allowed to return a single row."),
        MORE_THAN_ONE_COLUMN("42X39", "Subquery is only allowed to return a single column."),
        INVALID_TEXT_FOR_TYPE("22018", "Invalid character string format for type {0}."),
        CURSOR_EXISTS("X0X60", "A cursor with name ''{0}'' already exists."),
        NO_SUCH_CURSOR("42X30", "Cursor ''{0}'' not found. Verify that autocommit is off."),
        MARKING_NOT_PERMITTED("42Y90", "FOR UPDATE is not permitted in this type of statement.  "),
        NO_SUCH_INDEX_IN_HINT("42Y46", "Invalid Properties list in FROM list.  There is no index ''{0}'' on table ''{1}''."),
        INVALID_HINT("42Y44", "Invalid key ''{0}'' specified in the Properties list of a FROM list. The case-sensitive keys that are currently supported are ''{1}''. "),
        PARAMETER_WITHOUT_VALUE("07000", "At least one parameter to the current statement is uninitialized."),
        PARAMETER_OUT_OF_RANGE("XCL13", "The parameter position ''{0}'' is out of range.  The number of parameters for this prepared  statement is ''{1}''."),
        NOT_A_QUESTION("X0Y78", "Statement.executeQuery() cannot be called with a statement that returns a row count."),
        TOTAL_NOT_ALLOWED("42903", "Invalid use of an aggregate function."),
        NOT_COMPARABLE("42818", "Comparisons between ''{0}'' and ''{1}'' are not supported. Types must be comparable. String types must also have matching collation. If collation does not match, a possible solution is to cast operands to force them to the default collation (e.g. SELECT tablename FROM sys.systables WHERE CAST(tablename AS VARCHAR(128)) = ''T1'')"),
        SUBSTRING_OUT_OF_RANGE("22011", "The second or third argument of the SUBSTR function is out of range."),
        INVALID_OFFSET("2201X", "Invalid row count for OFFSET, must be >= 0."),
        INVALID_LIMIT("2201W", "Row count for FIRST/NEXT must be >= 1 and row count for LIMIT must be >= 0."),
        NOT_EXPOSED("42X10", "''{0}'' is not an exposed table name in the scope in which it appears."),
        NOT_CONVERTIBLE("42846", "Cannot convert types ''{0}'' to ''{1}''."),
        OPERATOR_NOT_SUPPORTED("42Y95", "The ''{0}'' operator with a left operand type of ''{1}'' and a right operand type of ''{2}'' is not supported."),
        NO_SUCH_ORDER_COLUMN("42X77", "Column position ''{0}'' is out of range for the query expression."),
        VALUES_SIZE_DIFFERS("42X59", "The number of columns in each VALUES constructor must be the same."),
        NAMES_COUNT_DIFFERS("42X32", "The number of columns in the derived column list must match the number of columns in table ''{0}''."),
        NOT_IN_ANSWER("42X78", "Column ''{0}'' is not in the result of the query expression."),
        PARAMETER_IN_SELECT_LIST("42X34", "There is a ? parameter in the select list.  This is not allowed."),
        CHECK_VIOLATED("23513", "The check constraint ''{1}'' was violated while performing an INSERT or UPDATE on table ''{0}''."),
        NO_CURRENT_ROW("24000", "Invalid cursor state - no current row."),
        NOT_TABLE_OF_CURSOR_TO_REMOVE("42X28", "Delete table ''{0}'' is not target of cursor ''{1}''."),
        NOT_TABLE_OF_CURSOR_TO_CHANGE("42X29", "Update table ''{0}'' is not the target of cursor ''{1}''."),
        NO_ROW_FOUND("02000", "No row was found for FETCH, UPDATE or DELETE; or the result of a query is an empty table."),
        ALREADY_STARTED_ELSEWHERE("XSDB6", "Another instance of Derby may have already booted the database {0}."),
        STORAGE_FAILED("XSLA4", "Error encountered when attempting to write the transaction recovery log. Most likely the disk holding the recovery log is full. If the disk is full, the only way to proceed is to free up space on the disk by either expanding it or deleting files not related to Derby. It is also possible that the file system and/or disk where the Derby transaction log resides is read-only. The error can also be encountered if the disk or file system has failed."),
        UNSUPPORTED_VERSION("XCW00", "Unsupported upgrade from ''{0}'' to ''{1}''."),
        PLACE_NOT_USABLE("XBM0H", "Directory {0} cannot be created."),
        NOT_A_DATABASE("XBM0A", "The database directory ''{0}'' exists. However, it does not contain the expected ''{1}'' file. Perhaps Derby was brought down in the middle of creating this database. You may want to delete this directory and try creating the database again."),
        PLACE_TAKEN("XSDF0", "Could not create file {0} as it already exists."),
        DAMAGED_DATA("ZDB01", "The stored data at {0} is damaged: {1}."),
        NAME_MISSING("ZDB02", "A database without storage needs a name."),
        COPY_FAILED("ZDB03", "The backup copy at {0} could not be written: {1}."),
        DATABASE_NOT_RUNNING("ZDB04", "The database {0} is not running."),
        FOREIGN_KEY_NOT_MATCHED("X0Y45", "Foreign key constraint ''{0}'' cannot be added to or enabled on table {1} because one or more foreign keys do not have matching referenced keys.  "),
        CHECK_NOT_MET("X0Y59", "Attempt to add or enable constraint(s) on table ''{1}'' failed because the table contains {2} row(s) that violate the following check constraint(s): {0}."),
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
