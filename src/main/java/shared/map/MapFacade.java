package shared.map;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;

import shared.map.iterator.MapObjectIterator;
import shared.map.visitor.CollisionVisitor;
import shared.map.visitor.TerrainVisitor;
import shared.tank.TerrainStrategy;

public final class MapFacade {
    private final AbstractMap map;

    public MapFacade() {
        this(GameMapFactory.create());
    }

    public MapFacade(AbstractMap map) {
        this.map = map;
    }

    public int getWidth() { return map.getWidth(); }
    public int getHeight() { return map.getHeight(); }

    public List<MapObject> getObjects() {
        return map.getObjects();
    }

    public Point getSpawnPoint(String team) {
        RespawnBeacon beacon = map.getRespawnBeacon(team);
        return new Point(beacon.getX(), beacon.getY());
    }

    public void setBaseOwner(int x, int y, String owner) {
        MapObjectIterator bases = map.createTypeIterator(Base.class);
        while (bases.hasNext()) {
            Base base = (Base) bases.next();
            if (base.getX() == x && base.getY() == y) {
                base.setTeam(owner);
                return;
            }
        }
    }

    public boolean collidesWithWall(MapObject mover) {
        CollisionVisitor collision = new CollisionVisitor(mover);
        MapObjectIterator nearby = map.createAreaIterator(bounds(mover));
        while (nearby.hasNext()) {
            nearby.next().accept(collision);
        }
        return collision.isBlocked();
    }

    public boolean isBlockedBy(MapObject mover, MapObject obstacle) {
        CollisionVisitor collision = new CollisionVisitor(mover);
        obstacle.accept(collision);
        return collision.isBlocked();
    }

    public TerrainStrategy getTerrainAt(MapObject mover) {
        TerrainVisitor terrain = new TerrainVisitor(mover);
        MapObjectIterator objects = map.createIterator();
        while (objects.hasNext()) {
            objects.next().accept(terrain);
        }
        return terrain.getTerrain();
    }

    private Rectangle bounds(MapObject object) {
        return new Rectangle(object.getX(), object.getY(), object.getWidth(), object.getHeight());
    }
}
