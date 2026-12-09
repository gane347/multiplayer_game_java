package server.pickup;

import shared.artifact.Artifact;
import shared.tank.state.StateManager;

public abstract class ArtifactSlot {
    private ArtifactSlot next;

    public ArtifactSlot setNextChain(ArtifactSlot next) {
        this.next = next;
        return next;
    }

    public abstract void handle(Artifact artifact, StateManager states);

    protected void passOn(Artifact artifact, StateManager states) {
        if (next != null) {
            next.handle(artifact, states);
        }
    }
}
