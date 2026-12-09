package server.pickup;

import shared.artifact.Artifact;
import shared.tank.state.StateManager;

public class AmmoBoxSlot extends ArtifactSlot {

    @Override
    public void handle(Artifact artifact, StateManager states) {
        if ("ammobox".equals(artifact.getType())) {
            states.ammoBoxPicked();
        } else {
            passOn(artifact, states);
        }
    }
}
