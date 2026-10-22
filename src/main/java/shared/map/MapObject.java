package shared.map;

import java.awt.Color;

public abstract class MapObject {
    private final int x;
    private final int y;
    private final int width;
    private final int height;

    protected MapObject(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public abstract Color getColor();
}
