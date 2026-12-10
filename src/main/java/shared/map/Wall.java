package shared.map;

import java.awt.Color;

import shared.map.visitor.MapObjectVisitor;

public final class Wall extends MapObject {
    public Wall(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public Color getColor() { return new Color(165, 165, 170); }

    @Override
    public void accept(MapObjectVisitor visitor) {
        visitor.visitWall(this);
    }
}
