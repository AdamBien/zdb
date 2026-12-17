package airhacks.zdb.schema.control;

import java.util.Set;
import airhacks.zdb.schema.entity.Schema;
import airhacks.zdb.schema.entity.Table;
import airhacks.zdb.transactions.entity.UnitOfWork;

/// Rejects a key or constraint that the rows of its table violate.
/// `schema` may not call `rows`, so `rows` hands this check to the definitions it works on.
public interface ExistingRows {

    void requireFitting(UnitOfWork unit, Schema schema, Table table, Set<String> addedNames);
}
