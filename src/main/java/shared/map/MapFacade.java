package shared.map;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;

import shared.tank.DefaultTerrainStrategy;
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
        for (MapObject object : map.getObjects()) {
            if (object instanceof Base base && base.getX() == x && base.getY() == y) {
                base.setTeam(owner);
                return;
            }
        }
    }

    public boolean collidesWithWall(MapObject mover) {
        for (MapObject object : map.getObjects()) {
            if (object instanceof Wall && bounds(mover).intersects(bounds(object))) {
                return true;
            }
        }
        return false;
    }

    public boolean overlaps(MapObject first, MapObject second) {
        return bounds(first).intersects(bounds(second));
    }

    public TerrainStrategy getTerrainAt(MapObject mover) {
        int centerX = mover.getX() + mover.getWidth() / 2;
        int centerY = mover.getY() + mover.getHeight() / 2;
        for (MapObject object : map.getObjects()) {
            if (object instanceof GroundObject ground && bounds(ground).contains(centerX, centerY)) {
                return ground.getTerrain();
            }
        }
        return new DefaultTerrainStrategy();
    }

    private Rectangle bounds(MapObject object) {
        return new Rectangle(object.getX(), object.getY(), object.getWidth(), object.getHeight());
    }
}
