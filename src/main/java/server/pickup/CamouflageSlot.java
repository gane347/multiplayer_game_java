package server.pickup;

import shared.artifact.Artifact;
import shared.tank.state.StateManager;

public class CamouflageSlot extends ArtifactSlot {

    @Override
    public void handle(Artifact artifact, StateManager states) {
        if ("camouflage".equals(artifact.getType())) {
            states.camouflagePicked();
        } else {
            passOn(artifact, states);
        }
    }
}
