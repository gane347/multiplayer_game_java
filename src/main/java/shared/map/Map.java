package shared.map;

import java.util.List;

public final class Map {
    private final ObjectFactory factory = new DefaultObjectFactory();
    private final List<MapObjects> objects;

    public Map() {
        int wallThickness = 14;
        int mapWidth = 800;
        int mapHeight = 600;
        int baseWidth = 68;
        int baseHeight = 54;
        int beaconSize = 38;

        objects = List.of(
                factory.createObject("wall", 0, 0, mapWidth, wallThickness, null),
                factory.createObject("wall", 0, mapHeight - wallThickness, mapWidth, wallThickness, null),
                factory.createObject("wall", 0, 0, wallThickness, mapHeight, null),
                factory.createObject("wall", mapWidth - wallThickness, 0, wallThickness, mapHeight, null),
                factory.createObject("base", 80, 273, baseWidth, baseHeight, "red"),
                factory.createObject("base", 652, 273, baseWidth, baseHeight, "blue"),
                factory.createObject("base", 373, 90, baseWidth, baseHeight, null),
                factory.createObject("base", 250, 450, baseWidth, baseHeight, null),
                factory.createObject("base", 496, 450, baseWidth, baseHeight, null),
                factory.createObject("respawnBeacon", 58, 210, beaconSize, beaconSize, "red"),
                factory.createObject("respawnBeacon", 704, 360, beaconSize, beaconSize, "blue")
        );
    }

    public List<MapObjects> getObjects() { return objects; }

    public RespawnBeacon getRespawnBeacon(String team) {
        for (MapObjects object : objects) {
            if (object instanceof RespawnBeacon beacon && team.equals(beacon.getTeam())) return beacon;
        }
        throw new IllegalArgumentException("No respawn beacon exists for team: " + team);
    }
}
