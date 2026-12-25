# Finish a transaction: simplified flow

An application commits a transaction that has changed rows, with automatic
commit disabled. On success, the connection stays open and later statements
can see the committed result. This diagram shows the commit path.

```mermaid
flowchart TD
    subgraph app["Application"]
        s1["1. Request commit"]
        s7["7. Continue using the connection"]
    end
    subgraph tx["Transactions"]
        s2["2. Start confirming the writer's work"]
        s4["4. Clear undo and start publication"]
        s6["6. Release the writer role"]
    end
    subgraph recovery["Journal"]
        s3["3. Keep the change in the journal"]
    end
    subgraph storage["Schema and paged row storage"]
        s5["5. Publish the new committed views"]
    end
    s1 --> s2 --> s3 --> s4 --> s5 --> s6 --> s7
```

## Essential notes

- **3:** A persistent database writes the existing journal format. An
  in-memory database has no durable journal write. The journal may serialize
  complete changed tables at commit; ordinary row changes do not do so.
- **3–5:** Readers do not hold the publication lock while the journal is
  written. If the journal write fails, the new views are not published and
  the manual transaction remains open so it can be rolled back.
- **5:** Schema and row views are published together under a short lock.
  Readers then use their captured committed views without holding that lock.
- **4–6:** Rollback instead runs undo records in reverse order. A rollback to
  a savepoint undoes only later work; a full rollback undoes all work in the
  transaction. Automatic numbers already allocated are not returned.
- **4–6:** Undo records and obsolete page versions can be reclaimed after the
  transaction ends. Published pages become immutable. Older committed pages
  stay alive while a reader, cursor, backup, or other valid view still needs them.

## Example: undo only the later change

Start with an empty `items` table as in the
[row-change example](storage-change-flow.md#example-a-failed-statement).

```sql
-- Turn automatic commit off.
INSERT INTO items VALUES (1);
SAVEPOINT before_second ON ROLLBACK RETAIN CURSORS;
INSERT INTO items VALUES (2);
ROLLBACK TO SAVEPOINT before_second;
COMMIT;
```

After the commit, `items` contains `1` but not `2`. A full rollback instead
of the final commit would also undo the first insert.

## Go deeper

- See the [storage picture and page example](incremental-storage.md#layer-1-the-big-picture).
- Follow the [row-change flow](storage-change-flow.md).
- Read about [page ownership and recovery](incremental-storage.md#layer-3-how-the-storage-works).

## Source checkpoints

- [Commit and snapshot coordination](../src/main/java/airhacks/zdb/transactions/control/RunningWork.java).
- [Undo stack, savepoints, and end actions](../src/main/java/airhacks/zdb/transactions/entity/UnitOfWork.java).
- [Page publication and reclamation](../src/main/java/airhacks/zdb/rows/control/StoredRows.java).
- [Journal writes](../src/main/java/airhacks/zdb/recovery/control/StoredJournal.java) and
  [backup snapshot](../src/main/java/airhacks/zdb/recovery/control/Places.java).
