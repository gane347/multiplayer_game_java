package shared.map.maps;

import shared.map.AbstractMap;

public final class IcefieldMap extends AbstractMap {
    public IcefieldMap() {
        buildMap();
    }

    @Override
    protected void addTerrain() {
        addObject("ice", 100, 90, 180, 160, null);
        addObject("ice", 520, 350, 180, 160, null);
        addObject("water", 330, 205, 140, 190, null);
        addObject("bush", 120, 350, 85, 85, null);
        addObject("bush", 595, 165, 85, 85, null);
        addObject("mud", 300, 90, 90, 70, null);
        addObject("mud", 410, 440, 90, 70, null);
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
        addObject("wall", 250, 220, 80, wallThickness, null);
        addObject("wall", 470, 366, 80, wallThickness, null);
    }

    @Override
    protected void addBases() {
        int baseWidth = 68;
        int baseHeight = 54;
        addObject("base", 70, 273, baseWidth, baseHeight, "red");
        addObject("base", 662, 273, baseWidth, baseHeight, "blue");
        addObject("base", 366, 273, baseWidth, baseHeight, null);
        addObject("base", 185, 125, baseWidth, baseHeight, null);
        addObject("base", 547, 421, baseWidth, baseHeight, null);
    }

    @Override
    protected void addRespawnBeacons() {
        int beaconSize = 38;
        addObject("respawnBeacon", 48, 210, beaconSize, beaconSize, "red");
        addObject("respawnBeacon", 714, 360, beaconSize, beaconSize, "blue");
    }
}
