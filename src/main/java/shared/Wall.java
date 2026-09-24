package shared;

import java.awt.Color;

public final class Wall extends MapObjects {
    public Wall(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public Color getColor() {
        return new Color(70, 70, 78);
    }
}