package shared.artifact;

import java.awt.Color;
import shared.tank.state.TankContext;

public final class Camouflage extends Artifact {
    public Camouflage(String id, int x, int y) {
        super(id, x, y);
    }

    @Override
    public String getType() {
        return "camouflage";
    }

    @Override
    public Color getColor() {
        return new Color(107, 112, 56);
    }

    @Override
    public void pickedUpBy(TankContext tank) {
        tank.getState().camouflagePicked(tank);
    }
}
