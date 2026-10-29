package client.commands;

import java.util.Objects;
import client.Session;

public final class ChangeTankCommand implements UndoableCommand {
    private final Session session;
    private final String requestedTankType;
    private String previousTankType;
    private boolean executed;

    public ChangeTankCommand(Session session, String requestedTankType) {
        this.session = Objects.requireNonNull(session, "session must not be null");
        this.requestedTankType = Objects.requireNonNull(requestedTankType, "tank type must not be null");
    }

    @Override
    public void execute() {
        if (!session.getTankFactory().getTankTypes().contains(requestedTankType)) {
            executed = false;
            return;
        }
        previousTankType = session.getSelectedTankType();
        if (requestedTankType.equals(previousTankType)) {
            executed = false;
            return;
        }
        session.changeTank(requestedTankType);
        executed = requestedTankType.equals(session.getSelectedTankType());
    }

    public String getPreviousTankType() {
        return previousTankType;
    }

    @Override
    public void undo() {
        if (!executed || previousTankType == null) {
            return;
        }
        session.changeTank(previousTankType);
        executed = false;
    }
}
