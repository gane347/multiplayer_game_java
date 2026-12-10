package shared.map.maps;

import shared.map.AbstractMap;

public final class IcefieldMap extends AbstractMap {
    public IcefieldMap() {
        buildMap();
    }

    @Override
    protected void addTerrain() {
        addObject("ice", 300, 270, 900, 750, null);
        addObject("ice", 1560, 1050, 840, 750, null);
        addObject("water", 990, 615, 420, 570, null);
        addObject("bush", 360, 1050, 255, 255, null);
        addObject("bush", 1785, 495, 255, 255, null);
        addObject("mud", 900, 270, 270, 210, null);
        addObject("mud", 1230, 1320, 270, 210, null);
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
        addObject("wall", 750, 660, 240, wallThickness, null);
        addObject("wall", 1410, 1098, 240, wallThickness, null);
    }

    @Override
    protected void addBases() {
        int baseWidth = 68;
        int baseHeight = 54;
        addObject("base", 278, 873, baseWidth, baseHeight, "red");
        addObject("base", 2054, 873, baseWidth, baseHeight, "blue");
        addObject("base", 1166, 873, baseWidth, baseHeight, null);
        addObject("base", 623, 429, baseWidth, baseHeight, null);
        addObject("base", 1709, 1317, baseWidth, baseHeight, null);
    }

    @Override
    protected void addRespawnBeacons() {
        int beaconSize = 38;
        addObject("respawnBeacon", 182, 668, beaconSize, beaconSize, "red");
        addObject("respawnBeacon", 2180, 1118, beaconSize, beaconSize, "blue");
    }
}
