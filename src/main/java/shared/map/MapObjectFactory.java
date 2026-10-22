package shared.map;

public interface MapObjectFactory {
    Wall createWall(int x, int y, int width, int height);
    Base createBase(int x, int y, int size, String team);
    RespawnBeacon createRespawnBeacon(int x, int y, int size, String team);
    GroundObject createGroundObject(int x, int y, int width, int height, GroundObjectStrategy strategy);
}
