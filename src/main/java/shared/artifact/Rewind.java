package shared.artifact;

import java.awt.Color;

public final class Rewind extends Artifact {
    public Rewind(String id, int x, int y) { super(id, x, y); }
    @Override public String getType() { return "rewind"; }
    @Override public Color getColor() { return new Color(155, 90, 225); }
}
