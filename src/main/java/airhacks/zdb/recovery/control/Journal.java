package airhacks.zdb.recovery.control;

import airhacks.zdb.transactions.entity.UnitOfWork;

/// Keeps the changes of a unit of work before the unit of work is reported as confirmed.
/// A database without storage keeps nothing; a database with storage rejects the confirmation when host storage fails.
public interface Journal {

    void keep(UnitOfWork unit);
}
