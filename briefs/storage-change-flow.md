# Change rows: simplified flow

An application inserts, updates, or deletes rows on a connection with
automatic commit disabled. This successful flow ends when ZDB returns the
number of affected rows; the transaction has not committed yet.

```mermaid
flowchart TD
    subgraph app["Application"]
        s1["1. Request a row change"]
        s7["7. Receive the affected-row count"]
    end
    subgraph session["JDBC and session"]
        s2["2. Use the current transaction and acquire the writer role"]
        s6["6. Return the result"]
    end
    subgraph rows["Row changes and checks"]
        s3["3. Draft the changed rows"]
        s4["4. Check the proposed table views"]
    end
    subgraph storage["Paged row storage and undo"]
        s5["5. Apply changed slots and remember how to undo them"]
    end
    s1 --> s2 --> s3 --> s4 --> s5 --> s6 --> s7
```

## Essential notes

- **2:** ZDB has one writer at a time. Another writer waits or receives the
  existing lock-timeout error; readers can still use committed data.
- **3–4:** The draft includes changes to other tables caused by a cascade.
  Constraint checks see the proposed table views. Expressions and subqueries
  read the table as it was before this statement.
- **4–5:** A rejected statement keeps none of its changes. Earlier successful
  statements in the same transaction stay in place. If applying a draft
  fails, ZDB uses an internal undo checkpoint to reverse that application.
- **5:** The writer copies a committed page on its first change and reuses
  that copy while it is needed. If rollback restores the page to its original
  contents, ZDB can discard the copy; a later change may copy it again.
  Unchanged pages are shared; undo records keep the affected slot and its
  previous row, not a complete old table. A new page needs no old-page copy.
- **7:** Other connections cannot see these uncommitted changes. With
  automatic commit enabled, ZDB also commits before the statement returns.

## Example: a failed statement

```sql
CREATE TABLE items (id INT NOT NULL PRIMARY KEY);
-- Turn automatic commit off.
INSERT INTO items VALUES (1);
INSERT INTO items VALUES (2), (1); -- rejected: 1 already exists
```

The second insert adds neither row. The first insert is still in the
transaction and can be committed or rolled back.

## Go deeper

- See the [storage picture and page example](incremental-storage.md#layer-1-the-big-picture).
- Follow [commit, rollback, and savepoints](storage-transaction-flow.md).
- See [deterministic accounting and measurements](incremental-storage.md#layer-4-accounting-and-benchmarks).

## Source checkpoints

- [Statement and transaction entry](../src/main/java/airhacks/zdb/transactions/control/Session.java).
- [Drafts, validation, and cascades](../src/main/java/airhacks/zdb/rows/control/Changes.java).
- [Row IDs, page editors, and undo registration](../src/main/java/airhacks/zdb/rows/control/StoredRows.java).
- [Page copy-on-write](../src/main/java/airhacks/zdb/rows/control/PagedRows.java).
