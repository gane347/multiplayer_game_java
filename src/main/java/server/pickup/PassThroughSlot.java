package server.pickup;

import shared.artifact.Artifact;
import shared.tank.state.StateManager;

public class PassThroughSlot extends ArtifactSlot {

    @Override
    public void handle(Artifact artifact, StateManager states) {
        System.out.println("[server] artifact '" + artifact.getType() + "' has no effect");
    }
}
