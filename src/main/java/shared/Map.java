package shared;

import java.util.List;

public final class Map {

    private final MapObjectAbstractFactory abstractFactory;
    private final ObjectFactory factory;

    private final List<MapObjects> objects;

    public Map() {

        abstractFactory = new DefaultMapObjectAbstractFactory();
        factory = abstractFactory.createObjectFactory();

        int wallThickness = 14;
        int mapWidth = 800;
        int mapHeight = 600;
        int baseSize = 54;
        int beaconSize = 30;

        objects = List.of(
                factory.createObject(
                        "wall",
                        0,
                        0,
                        mapWidth,
                        wallThickness,
                        null
                ),

                factory.createObject(
                        "wall",
                        0,
                        mapHeight - wallThickness,
                        mapWidth,
                        wallThickness,
                        null
                ),

                factory.createObject(
                        "wall",
                        0,
                        0,
                        wallThickness,
                        mapHeight,
                        null
                ),

                factory.createObject(
                        "wall",
                        mapWidth - wallThickness,
                        0,
                        wallThickness,
                        mapHeight,
                        null
                ),

                factory.createObject(
                        "base",
                        80,
                        273,
                        baseSize,
                        baseSize,
                        "red"
                ),

                factory.createObject(
                        "base",
                        666,
                        273,
                        baseSize,
                        baseSize,
                        "blue"
                ),

                factory.createObject(
                        "base",
                        373,
                        90,
                        baseSize,
                        baseSize,
                        null
                ),

                factory.createObject(
                        "base",
                        250,
                        450,
                        baseSize,
                        baseSize,
                        null
                ),

                factory.createObject(
                        "base",
                        496,
                        450,
                        baseSize,
                        baseSize,
                        null
                ),

                factory.createObject(
                        "respawnBeacon",
                        58,
                        210,
                        beaconSize,
                        beaconSize,
                        "red"
                ),

                factory.createObject(
                        "respawnBeacon",
                        712,
                        360,
                        beaconSize,
                        beaconSize,
                        "blue"
                )
        );
    }

    public List<MapObjects> getObjects() {
        return objects;
    }

    public RespawnBeacon getRespawnBeacon(String team) {
        for (MapObjects object : objects) {
            if (object instanceof RespawnBeacon beacon
                    && team.equals(beacon.getTeam())) {
                return beacon;
            }
        }

        throw new IllegalArgumentException(
                "No respawn beacon exists for team: " + team
        );
    }
}