package shared.map.maps;

import shared.map.AbstractMap;

public final class ClassicMap extends AbstractMap {

    public ClassicMap() {
        buildMap();
    }

    @Override
    protected void addTerrain() {
        addObject("water", 330, 240, 140, 110, null);
        addObject("mud", 160, 110, 130, 80, null);
        addObject("bush", 520, 120, 90, 90, null);
        addObject("bush", 120, 430, 80, 80, null);
        addObject("ice", 590, 460, 150, 90, null);
    }

    @Override
    protected void addBoundaries() {
        int wallThickness = 14;
        int mapWidth = 800;
        int mapHeight = 600;
        addObject("wall", 0, 0, mapWidth, wallThickness, null);
        addObject("wall", 0, mapHeight - wallThickness, mapWidth, wallThickness, null);
        addObject("wall", 0, 0, wallThickness, mapHeight, null);
        addObject("wall", mapWidth - wallThickness, 0, wallThickness, mapHeight, null);
    }

    @Override
    protected void addBases() {
        int baseWidth = 68;
        int baseHeight = 54;
        addObject("base", 80, 273, baseWidth, baseHeight, "red");
        addObject("base", 652, 273, baseWidth, baseHeight, "blue");
        addObject("base", 373, 90, baseWidth, baseHeight, null);
        addObject("base", 250, 450, baseWidth, baseHeight, null);
        addObject("base", 496, 450, baseWidth, baseHeight, null);
    }

    @Override
    protected void addRespawnBeacons() {
        int beaconSize = 38;
        addObject("respawnBeacon", 58, 210, beaconSize, beaconSize, "red");
        addObject("respawnBeacon", 704, 360, beaconSize, beaconSize, "blue");
    }
}
