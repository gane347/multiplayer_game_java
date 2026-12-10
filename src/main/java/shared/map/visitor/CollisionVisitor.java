package shared.map.visitor;

import java.awt.Rectangle;

import shared.map.Base;
import shared.map.GroundObject;
import shared.map.MapObject;
import shared.map.RespawnBeacon;
import shared.map.TankMapObjectAdapter;
import shared.map.Wall;

public final class CollisionVisitor implements MapObjectVisitor {
    private final Rectangle moverBounds;
    private boolean blocked;

    public CollisionVisitor(MapObject mover) {
        this.moverBounds = bounds(mover);
    }

    @Override
    public void visitWall(Wall wall) {
        blockIfOverlapping(wall);
    }

    @Override
    public void visitBase(Base base) {
    }

    @Override
    public void visitRespawnBeacon(RespawnBeacon beacon) {
    }

    @Override
    public void visitGroundObject(GroundObject ground) {
    }

    @Override
    public void visitTank(TankMapObjectAdapter tank) {
        blockIfOverlapping(tank);
    }

    public boolean isBlocked() {
        return blocked;
    }

    private void blockIfOverlapping(MapObject obstacle) {
        if (moverBounds.intersects(bounds(obstacle))) {
            blocked = true;
        }
    }

    private static Rectangle bounds(MapObject object) {
        return new Rectangle(object.getX(), object.getY(), object.getWidth(), object.getHeight());
    }
}
