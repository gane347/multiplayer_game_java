package shared.artifact;

import java.awt.Color;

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
}
