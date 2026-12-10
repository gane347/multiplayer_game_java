package shared.map;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import shared.map.iterator.MapObjectCollection;
import shared.map.iterator.MapObjectIterator;
import shared.map.iterator.SpatialGrid;
import shared.map.iterator.TypeFilterIterator;

public abstract class AbstractMap implements MapObjectCollection {
    public static final int WIDTH = 2400;
    public static final int HEIGHT = 1800;
    private static final int GRID_CELL_SIZE = 200;

    public final int getWidth() { return WIDTH; }
    public final int getHeight() { return HEIGHT; }
    private final ObjectFactory factory = new DefaultObjectFactory();
    private final List<MapObject> objects = new ArrayList<>();
    private List<MapObject> builtObjects;
    private SpatialGrid grid;

    protected final void buildMap() {
        if (builtObjects != null) {
            throw new IllegalStateException("Map has already been built");
        }
        addTerrain();
        addBoundaries();
        addBases();
        addRespawnBeacons();
        builtObjects = List.copyOf(objects);
        grid = new SpatialGrid(builtObjects, WIDTH, HEIGHT, GRID_CELL_SIZE);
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

    @Override
    public final MapObjectIterator createIterator() {
        return createTypeIterator(MapObject.class);
    }

    public final MapObjectIterator createTypeIterator(Class<? extends MapObject> type) {
        return new TypeFilterIterator(getObjects(), type);
    }

    public final MapObjectIterator createAreaIterator(Rectangle area) {
        getObjects();
        return grid.createAreaIterator(area);
    }

    public final RespawnBeacon getRespawnBeacon(String team) {
        MapObjectIterator beacons = createTypeIterator(RespawnBeacon.class);
        while (beacons.hasNext()) {
            RespawnBeacon beacon = (RespawnBeacon) beacons.next();
            if (team.equals(beacon.getTeam())) {
                return beacon;
            }
        }
        throw new IllegalArgumentException("No respawn beacon exists for team: " + team);
    }
}
