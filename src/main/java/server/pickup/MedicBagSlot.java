package server.pickup;

import shared.artifact.Artifact;
import shared.tank.state.StateManager;

public class MedicBagSlot extends ArtifactSlot {

    @Override
    public void handle(Artifact artifact, StateManager states) {
        if ("medicbag".equals(artifact.getType())) {
            states.getTank().addMedkit();
        } else {
            passOn(artifact, states);
        }
    }
}
