package shared.map.maps;

import shared.map.AbstractMap;

public final class RuinsMap extends AbstractMap {
    public RuinsMap() {
        buildMap();
    }

    @Override
    protected void addTerrain() {
        addObject("mud", 100, 100, 180, 110, null);
        addObject("mud", 520, 390, 180, 110, null);
        addObject("water", 350, 80, 100, 135, null);
        addObject("water", 350, 385, 100, 135, null);
        addObject("bush", 120, 370, 75, 75, null);
        addObject("bush", 605, 155, 75, 75, null);
        addObject("ice", 290, 255, 75, 90, null);
        addObject("ice", 435, 255, 75, 90, null);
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
        addObject("wall", 190, 225, 125, wallThickness, null);
        addObject("wall", 485, 361, 125, wallThickness, null);
        addObject("wall", 315, 225, wallThickness, 70, null);
        addObject("wall", 470, 305, wallThickness, 70, null);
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
