package client.commands;

import java.util.Objects;

import client.Session;


public final class MoveTankCommand implements Command {
    private final Session session;
    private final boolean up;
    private final boolean down;
    private final boolean left;
    private final boolean right;

    public MoveTankCommand(Session session, boolean up, boolean down,
                           boolean left, boolean right) {
        this.session = Objects.requireNonNull(session, "session must not be null");
        this.up = up;
        this.down = down;
        this.left = left;
        this.right = right;
    }

    @Override
    public void execute() {
        session.move(up, down, left, right);
    }
}
