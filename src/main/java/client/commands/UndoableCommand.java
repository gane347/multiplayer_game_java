package client.commands;

public interface UndoableCommand extends Command {
    void undo();
}
