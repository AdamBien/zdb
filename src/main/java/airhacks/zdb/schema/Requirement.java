package airhacks.zdb.schema;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/// Generated from the capability spec in [airhacks.zdb.schema] — do not edit.
/// Marks the boundary method or test that realizes the given requirement statements.
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Requirement {

    /// One constant per statement id in the spec's `## Requirements`.
    enum Rn {
        /// When the application defines a table with a name and at least one column, the BC shall keep the definition.
        R1_1("R1.1", "When the application defines a table with a name and at least one column, the BC shall keep the definition."),
        /// The BC shall support these kinds of value: whole number, decimal number, floating-point number, fixed-length text, limited-length text, date, time, timestamp, true/false, large text, large binary.
        R1_2("R1.2", "The BC shall support these kinds of value: whole number, decimal number, floating-point number, fixed-length text, limited-length text, date, time, timestamp, true/false, large text, large binary."),
        /// The BC shall accept for each column the options "must have a value", "default value" and "automatic numbering".
        R1_3("R1.3", "The BC shall accept for each column the options \"must have a value\", \"default value\" and \"automatic numbering\"."),
        /// The BC shall accept in a table definition one primary key, unique keys, foreign keys and checks.
        R1_4("R1.4", "The BC shall accept in a table definition one primary key, unique keys, foreign keys and checks."),
        /// The BC shall accept for each foreign key what happens when the application removes the row it points to.
        R1_5("R1.5", "The BC shall accept for each foreign key what happens when the application removes the row it points to."),
        /// If a table, view or synonym of the same name exists in the schema, then the BC shall reject the definition and change nothing.
        R1_6("R1.6", "If a table, view or synonym of the same name exists in the schema, then the BC shall reject the definition and change nothing."),
        /// If a column has a kind of value that R1.2 does not list, then the BC shall reject the definition.
        R1_7("R1.7", "If a column has a kind of value that R1.2 does not list, then the BC shall reject the definition."),
        /// If a foreign key points to a table or key that does not exist, then the BC shall reject the definition.
        R1_8("R1.8", "If a foreign key points to a table or key that does not exist, then the BC shall reject the definition."),
        /// If Derby rejects the same table definition, then the BC shall reject it with the error that Derby gives.
        R1_9("R1.9", "If Derby rejects the same table definition, then the BC shall reject it with the error that Derby gives."),
        /// When the application adds a column to a table, the BC shall keep the column in the table definition.
        R2_1("R2.1", "When the application adds a column to a table, the BC shall keep the column in the table definition."),
        /// When the application adds a key or constraint to a table, the BC shall keep it in the table definition.
        R2_2("R2.2", "When the application adds a key or constraint to a table, the BC shall keep it in the table definition."),
        /// When the application removes a key or constraint from a table, the BC shall remove it from the table definition.
        R2_3("R2.3", "When the application removes a key or constraint from a table, the BC shall remove it from the table definition."),
        /// When the application alters a column of a table, the BC shall keep the altered column in the table definition.
        R2_4("R2.4", "When the application alters a column of a table, the BC shall keep the altered column in the table definition."),
        /// If existing rows violate the key or constraint to add, then the BC shall reject the change and leave the table as it was.
        R2_5("R2.5", "If existing rows violate the key or constraint to add, then the BC shall reject the change and leave the table as it was."),
        /// If the table to change does not exist, then the BC shall reject the change with the error that Derby gives.
        R2_6("R2.6", "If the table to change does not exist, then the BC shall reject the change with the error that Derby gives."),
        /// If Derby rejects the same change, then the BC shall reject it with the error that Derby gives.
        R2_7("R2.7", "If Derby rejects the same change, then the BC shall reject it with the error that Derby gives."),
        /// When the application renames a table, a column or an index, the BC shall keep the definition under the new name only.
        R3_1("R3.1", "When the application renames a table, a column or an index, the BC shall keep the definition under the new name only."),
        /// If the name to rename does not exist, then the BC shall reject the request with the error that Derby gives.
        R3_2("R3.2", "If the name to rename does not exist, then the BC shall reject the request with the error that Derby gives."),
        /// If the new name is already taken, then the BC shall reject the request with the error that Derby gives.
        R3_3("R3.3", "If the new name is already taken, then the BC shall reject the request with the error that Derby gives."),
        /// When the application removes a table, the BC shall remove the definition of the table, its keys, its constraints and its indexes.
        R4_1("R4.1", "When the application removes a table, the BC shall remove the definition of the table, its keys, its constraints and its indexes."),
        /// If the table to remove does not exist, then the BC shall reject the request with the error that Derby gives.
        R4_2("R4.2", "If the table to remove does not exist, then the BC shall reject the request with the error that Derby gives."),
        /// If a view or a foreign key of another table relies on the table to remove, then the BC shall give the response that Derby gives.
        R4_3("R4.3", "If a view or a foreign key of another table relies on the table to remove, then the BC shall give the response that Derby gives."),
        /// When the application defines an index with a name, a table and at least one of its columns, the BC shall keep the definition.
        R5_1("R5.1", "When the application defines an index with a name, a table and at least one of its columns, the BC shall keep the definition."),
        /// When the application defines an index with the option "no two rows share these values", the BC shall keep that option with the definition.
        R5_2("R5.2", "When the application defines an index with the option \"no two rows share these values\", the BC shall keep that option with the definition."),
        /// If the table or a column of the index does not exist, then the BC shall reject the definition with the error that Derby gives.
        R5_3("R5.3", "If the table or a column of the index does not exist, then the BC shall reject the definition with the error that Derby gives."),
        /// If an index of the same name exists in the schema, then the BC shall reject the definition and change nothing.
        R5_4("R5.4", "If an index of the same name exists in the schema, then the BC shall reject the definition and change nothing."),
        /// When the application removes an index, the BC shall remove its definition.
        R5_5("R5.5", "When the application removes an index, the BC shall remove its definition."),
        /// If the index to remove does not exist, then the BC shall reject the request with the error that Derby gives.
        R5_6("R5.6", "If the index to remove does not exist, then the BC shall reject the request with the error that Derby gives."),
        /// When the application defines a view with a name and a question in the SQL subset, the BC shall keep the definition.
        R6_1("R6.1", "When the application defines a view with a name and a question in the SQL subset, the BC shall keep the definition."),
        /// If the question of the view names something that does not exist, then the BC shall reject the definition with the error that Derby gives.
        R6_2("R6.2", "If the question of the view names something that does not exist, then the BC shall reject the definition with the error that Derby gives."),
        /// If a table, view or synonym of the same name exists in the schema, then the BC shall reject the definition and change nothing.
        R6_3("R6.3", "If a table, view or synonym of the same name exists in the schema, then the BC shall reject the definition and change nothing."),
        /// When the application removes a view, the BC shall remove its definition.
        R6_4("R6.4", "When the application removes a view, the BC shall remove its definition."),
        /// If the view to remove does not exist, then the BC shall reject the request with the error that Derby gives.
        R6_5("R6.5", "If the view to remove does not exist, then the BC shall reject the request with the error that Derby gives."),
        /// When the application defines a schema with a name, the BC shall keep the schema.
        R7_1("R7.1", "When the application defines a schema with a name, the BC shall keep the schema."),
        /// When the application switches to a schema, the BC shall resolve every later unqualified name in that schema.
        R7_2("R7.2", "When the application switches to a schema, the BC shall resolve every later unqualified name in that schema."),
        /// While the application has switched to no schema, the BC shall resolve unqualified names in the schema that Derby uses by default.
        R7_3("R7.3", "While the application has switched to no schema, the BC shall resolve unqualified names in the schema that Derby uses by default."),
        /// When the application removes an empty schema, the BC shall remove it.
        R7_4("R7.4", "When the application removes an empty schema, the BC shall remove it."),
        /// If a schema of the same name exists, then the BC shall reject the definition with the error that Derby gives.
        R7_5("R7.5", "If a schema of the same name exists, then the BC shall reject the definition with the error that Derby gives."),
        /// If the schema to switch to or to remove does not exist, then the BC shall reject the request with the error that Derby gives.
        R7_6("R7.6", "If the schema to switch to or to remove does not exist, then the BC shall reject the request with the error that Derby gives."),
        /// If the schema to remove is not empty, then the BC shall give the response that Derby gives.
        R7_7("R7.7", "If the schema to remove is not empty, then the BC shall give the response that Derby gives."),
        /// When the application defines a sequence with a name, the BC shall keep the definition.
        R8_1("R8.1", "When the application defines a sequence with a name, the BC shall keep the definition."),
        /// When the application defines a synonym for a table or view, the BC shall keep the definition.
        R8_2("R8.2", "When the application defines a synonym for a table or view, the BC shall keep the definition."),
        /// If the name of the sequence or synonym is already taken in the schema, then the BC shall reject the definition with the error that Derby gives.
        R8_3("R8.3", "If the name of the sequence or synonym is already taken in the schema, then the BC shall reject the definition with the error that Derby gives."),
        /// When the application removes a sequence or a synonym, the BC shall remove its definition.
        R8_4("R8.4", "When the application removes a sequence or a synonym, the BC shall remove its definition."),
        /// If the sequence or synonym to remove does not exist, then the BC shall reject the request with the error that Derby gives.
        R8_5("R8.5", "If the sequence or synonym to remove does not exist, then the BC shall reject the request with the error that Derby gives."),
        /// When the application declares a temporary table, the BC shall keep the definition for the session of the application.
        R9_1("R9.1", "When the application declares a temporary table, the BC shall keep the definition for the session of the application."),
        /// When the session of the application ends, the BC shall remove every temporary table of that session.
        R9_2("R9.2", "When the session of the application ends, the BC shall remove every temporary table of that session."),
        /// The BC shall offer the built-in tables of Derby for schemas, tables, columns, indexes, keys and constraints, checks, foreign keys, views, sequences, synonyms, dependencies and statistics.
        R10_1("R10.1", "The BC shall offer the built-in tables of Derby for schemas, tables, columns, indexes, keys and constraints, checks, foreign keys, views, sequences, synonyms, dependencies and statistics."),
        /// The BC shall give each built-in table the name and the columns that it has in Derby.
        R10_2("R10.2", "The BC shall give each built-in table the name and the columns that it has in Derby."),
        /// While a definition exists, the BC shall show it in the built-in tables with the rows that Derby gives for the same definition.
        R10_3("R10.3", "While a definition exists, the BC shall show it in the built-in tables with the rows that Derby gives for the same definition."),
        /// When the application removes a definition, the BC shall remove its rows from the built-in tables.
        R10_4("R10.4", "When the application removes a definition, the BC shall remove its rows from the built-in tables."),
        /// While the application has defined nothing, the BC shall show the built-in tables themselves in the built-in tables.
        R10_5("R10.5", "While the application has defined nothing, the BC shall show the built-in tables themselves in the built-in tables."),
        /// The BC shall offer no built-in table of Derby that R10.1 does not list.
        R10_6("R10.6", "The BC shall offer no built-in table of Derby that R10.1 does not list."),
        /// When the unit of work of a definition, change or removal is undone, the BC shall restore the definitions and the built-in tables to their earlier state.
        R11_1("R11.1", "When the unit of work of a definition, change or removal is undone, the BC shall restore the definitions and the built-in tables to their earlier state."),
        /// If the application stops before the unit of work of a definition, change or removal finishes, then the BC shall keep no trace of it.
        R11_2("R11.2", "If the application stops before the unit of work of a definition, change or removal finishes, then the BC shall keep no trace of it."),
        /// Where the definition-as-statement feature is included, the BC shall return the statement that defines a table, an index or a view.
        R12_1("R12.1", "Where the definition-as-statement feature is included, the BC shall return the statement that defines a table, an index or a view.");

        private final String id;
        private final String statement;

        Rn(String id, String statement) {
            this.id = id;
            this.statement = statement;
        }

        public String statement() {
            return this.statement;
        }

        @Override
        public String toString() {
            return this.id;
        }
    }

    Rn[] value();
}
