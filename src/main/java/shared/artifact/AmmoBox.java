package shared.artifact;

import java.awt.Color;

public final class AmmoBox extends Artifact {
    public AmmoBox(String id, int x, int y) {
        super(id, x, y);
    }

    @Override
    public String getType() {
        return "ammobox";
    }

    @Override
    public Color getColor() {
        return new Color(215, 150, 30);
    }
}
