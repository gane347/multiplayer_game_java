package server.pickup;

import shared.artifact.Artifact;
import shared.tank.state.StateManager;

public final class RewindSlot extends ArtifactSlot {
    @Override public void handle(Artifact artifact, StateManager states) {
        if ("rewind".equals(artifact.getType())) states.getTank().addRewindCharge();
        else passOn(artifact, states);
    }
}
