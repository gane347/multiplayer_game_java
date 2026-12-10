package server.memento;

import java.util.ArrayDeque;
import java.util.Deque;

public final class UndoHistory {
    private static final int LIMIT = 32;
    private final Deque<Memento> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private void push(Deque<Memento> stack, Memento value) {
        stack.addLast(value);
        if (stack.size() > LIMIT) stack.removeFirst();
    }
    public void record(Memento previous) { push(undo, previous); redo.clear(); }
    public Memento peek(boolean forward) { return (forward ? redo : undo).peekLast(); }
    public void restored(boolean forward, Memento previous) {
        (forward ? redo : undo).removeLast();
        push(forward ? undo : redo, previous);
    }
    public int undoCount() { return undo.size(); }
    public int redoCount() { return redo.size(); }
    public void clear() { undo.clear(); redo.clear(); }
}
