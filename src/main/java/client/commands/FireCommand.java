package client.commands;

import java.util.Objects;

import client.Session;

public final class FireCommand implements Command {
    private final Session session;
    private final double angle;

    public FireCommand(Session session, double angle) {
        this.session = Objects.requireNonNull(session, "session must not be null");
        this.angle = angle;
    }

    @Override
    public void execute() {
        session.fire(angle);
    }
}
