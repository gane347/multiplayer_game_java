package shared.map.maps;

import shared.map.AbstractMap;

public final class ClassicMap extends AbstractMap {

    public ClassicMap() {
        buildMap();
    }

    @Override
    protected void addTerrain() {
        addObject("water", 990, 720, 420, 330, null);
        addObject("mud", 480, 330, 390, 240, null);
        addObject("bush", 1560, 360, 270, 270, null);
        addObject("bush", 360, 1290, 240, 240, null);
        addObject("ice", 1770, 1380, 450, 270, null);
    }

    @Override
    protected void addBoundaries() {
        int wallThickness = 14;
        int mapWidth = getWidth();
        int mapHeight = getHeight();
        addObject("wall", 0, 0, mapWidth, wallThickness, null);
        addObject("wall", 0, mapHeight - wallThickness, mapWidth, wallThickness, null);
        addObject("wall", 0, 0, wallThickness, mapHeight, null);
        addObject("wall", mapWidth - wallThickness, 0, wallThickness, mapHeight, null);
    }

    @Override
    protected void addBases() {
        int baseWidth = 68;
        int baseHeight = 54;
        addObject("base", 308, 873, baseWidth, baseHeight, "red");
        addObject("base", 2024, 873, baseWidth, baseHeight, "blue");
        addObject("base", 1187, 324, baseWidth, baseHeight, null);
        addObject("base", 818, 1404, baseWidth, baseHeight, null);
        addObject("base", 1556, 1404, baseWidth, baseHeight, null);
    }

    @Override
    protected void addRespawnBeacons() {
        int beaconSize = 38;
        addObject("respawnBeacon", 212, 668, beaconSize, beaconSize, "red");
        addObject("respawnBeacon", 2150, 1118, beaconSize, beaconSize, "blue");
    }
}
