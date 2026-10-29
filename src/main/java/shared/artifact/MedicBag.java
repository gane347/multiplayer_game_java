package shared.artifact;

import java.awt.Color;

public final class MedicBag extends Artifact {
    public MedicBag(String id, int x, int y) {
        super(id, x, y);
    }

    @Override
    public String getType() {
        return "medicbag";
    }

    @Override
    public Color getColor() {
        return new Color(40, 165, 90);
    }
}
