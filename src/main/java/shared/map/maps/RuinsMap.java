package shared.map.maps;

import shared.map.AbstractMap;

public final class RuinsMap extends AbstractMap {
    public RuinsMap() {
        buildMap();
    }

    @Override
    protected void addTerrain() {
        addObject("mud", 300, 300, 540, 330, null);
        addObject("mud", 1560, 1170, 540, 330, null);
        addObject("water", 1050, 240, 300, 405, null);
        addObject("water", 1050, 1155, 300, 405, null);
        addObject("bush", 360, 1110, 225, 225, null);
        addObject("bush", 1815, 465, 225, 225, null);
        addObject("ice", 870, 765, 225, 270, null);
        addObject("ice", 1305, 765, 225, 270, null);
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
        addObject("wall", 570, 675, 375, wallThickness, null);
        addObject("wall", 1455, 1083, 375, wallThickness, null);
        addObject("wall", 945, 675, wallThickness, 210, null);
        addObject("wall", 1410, 915, wallThickness, 210, null);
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
