package shared.map;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;

import shared.tank.Tank;
import shared.tank.TankStats;
import shared.tank.TankStatsAdapter;

public final class MapFacade {
    private final Map map = new Map();

    public List<MapObject> getObjects() {
        return map.getObjects();
    }

    public Point getSpawnPoint(String team) {
        RespawnBeacon beacon = map.getRespawnBeacon(team);
        return new Point(beacon.getX(), beacon.getY());
    }

    public boolean collidesWithWall(int x, int y, int size) {
        Rectangle tankBounds = new Rectangle(x, y, size, size);
        for (MapObject object : map.getObjects()) {
            if (object instanceof Wall && tankBounds.intersects(bounds(object))) {
                return true;
            }
        }
        return false;
    }

    public TankStats getStatsAt(Tank tank, int x, int y) {
        TankStats stats = new TankStatsAdapter(tank);
        Rectangle tankBounds = new Rectangle(x, y, tank.getSize(), tank.getSize());
        for (MapObject object : map.getObjects()) {
            if (object instanceof GroundObject ground && tankBounds.intersects(bounds(ground))) {
                ground.setPlayerEffects(stats);
            }
        }
        return stats;
    }

    private Rectangle bounds(MapObject object) {
        return new Rectangle(object.getX(), object.getY(), object.getWidth(), object.getHeight());
    }
}
