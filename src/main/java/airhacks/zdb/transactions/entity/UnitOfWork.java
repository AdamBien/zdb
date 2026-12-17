package airhacks.zdb.transactions.entity;

import java.util.ArrayDeque;
import java.util.Deque;

public class UnitOfWork {

    Deque<Runnable> undoActions = new ArrayDeque<>();

    public void onUndo(Runnable action) {
        this.undoActions.push(action);
    }

    public void undo() {
        while (!this.undoActions.isEmpty()) {
            this.undoActions.pop().run();
        }
    }

    public void finish() {
        this.undoActions.clear();
    }
}
