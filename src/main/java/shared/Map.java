package shared;

import java.util.List;

public final class Map {
    private final List<MapObjects> objects;

    public Map() {
        int wallThickness = 14;
        int mapWidth = 800;
        int mapHeight = 600;
        int baseSize = 54;
        int beaconSize = 30;
        
        objects = List.of(
                new Wall(0, 0, mapWidth, wallThickness),
                new Wall(0, mapHeight - wallThickness, mapWidth, wallThickness),
                new Wall(0, 0, wallThickness, mapHeight),
                new Wall(mapWidth - wallThickness, 0, wallThickness, mapHeight),
                new Base(80, 273, baseSize, "red"),
                new Base(666, 273, baseSize, "blue"),
                new Base(373, 90, baseSize, null),
                new Base(250, 450, baseSize, null),
                new Base(496, 450, baseSize, null),
                new RespawnBeacon(58, 210, beaconSize, "red"),
                new RespawnBeacon(712, 360, beaconSize, "blue")
        );
    }

    public List<MapObjects> getObjects() {
        return objects;
    }

    public RespawnBeacon getRespawnBeacon(String team) {
        for (MapObjects object : objects) {
            if (object instanceof RespawnBeacon beacon && team.equals(beacon.getTeam())) {
                return beacon;
            }
        }
        throw new IllegalArgumentException("No respawn beacon exists for team: " + team);
    }
}