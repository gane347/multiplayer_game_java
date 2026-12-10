package shared.map;

import java.util.ArrayList;
import java.util.List;

public abstract class AbstractMap {
    public static final int WIDTH = 2400;
    public static final int HEIGHT = 1800;

    public final int getWidth() { return WIDTH; }
    public final int getHeight() { return HEIGHT; }
    private final ObjectFactory factory = new DefaultObjectFactory();
    private final List<MapObject> objects = new ArrayList<>();
    private List<MapObject> builtObjects;

    protected final void buildMap() {
        if (builtObjects != null) {
            throw new IllegalStateException("Map has already been built");
        }
        addTerrain();
        addBoundaries();
        addBases();
        addRespawnBeacons();
        builtObjects = List.copyOf(objects);
    }

    protected abstract void addTerrain();

    protected abstract void addBoundaries();

    protected abstract void addBases();

    protected abstract void addRespawnBeacons();

    protected final void addObject(String type, int x, int y, int width, int height, String team) {
        if (builtObjects != null) {
            throw new IllegalStateException("Cannot add objects after the map has been built");
        }
        objects.add(factory.createObject(type, x, y, width, height, team));
    }

    public final List<MapObject> getObjects() {
        if (builtObjects == null) {
            throw new IllegalStateException("Map has not been built");
        }
        return builtObjects;
    }

    public final RespawnBeacon getRespawnBeacon(String team) {
        for (MapObject object : objects) {
            if (object instanceof RespawnBeacon beacon && team.equals(beacon.getTeam())) {
                return beacon;
            }
        }
        throw new IllegalArgumentException("No respawn beacon exists for team: " + team);
    }
}
