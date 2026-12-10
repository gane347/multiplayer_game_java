package shared.map;

import java.awt.Color;

import shared.map.visitor.MapObjectVisitor;

import shared.tank.DefaultTerrainStrategy;
import shared.tank.TerrainStrategy;

public final class GroundObject extends MapObject {
    private TerrainStrategy terrain;
    private final Color color;

    public GroundObject(int x, int y, int width, int height, TerrainStrategy terrain, Color color) {
        super(x, y, width, height);
        setTerrain(terrain);
        this.color = color;
    }

    public TerrainStrategy getTerrain() {
        return terrain;
    }

    public void setTerrain(TerrainStrategy terrain) {
        this.terrain = terrain == null ? new DefaultTerrainStrategy() : terrain;
    }

    @Override
    public Color getColor() { return color; }

    @Override
    public void accept(MapObjectVisitor visitor) {
        visitor.visitGroundObject(this);
    }
}
