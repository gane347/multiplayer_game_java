package shared.map.visitor;

import java.awt.Rectangle;

import shared.map.Base;
import shared.map.GroundObject;
import shared.map.MapObject;
import shared.map.RespawnBeacon;
import shared.map.Wall;
import shared.tank.DefaultTerrainStrategy;
import shared.tank.TerrainStrategy;

public final class TerrainVisitor implements MapObjectVisitor {
    private final int centerX;
    private final int centerY;
    private TerrainStrategy terrain;

    public TerrainVisitor(MapObject mover) {
        this.centerX = mover.getX() + mover.getWidth() / 2;
        this.centerY = mover.getY() + mover.getHeight() / 2;
    }

    @Override
    public void visitGroundObject(GroundObject ground) {
        Rectangle bounds = new Rectangle(ground.getX(), ground.getY(), ground.getWidth(), ground.getHeight());
        if (terrain == null && bounds.contains(centerX, centerY)) {
            terrain = ground.getTerrain();
        }
    }

    @Override
    public void visitWall(Wall wall) {
    }

    @Override
    public void visitBase(Base base) {
    }

    @Override
    public void visitRespawnBeacon(RespawnBeacon beacon) {
    }

    public TerrainStrategy getTerrain() {
        return terrain == null ? new DefaultTerrainStrategy() : terrain;
    }
}
