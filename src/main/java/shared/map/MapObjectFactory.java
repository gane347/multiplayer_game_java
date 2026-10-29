package shared.map;

import java.awt.Color;

public interface MapObjectFactory {
    Wall createWall(int x, int y, int width, int height);
    Base createBase(int x, int y, int size, String team);
    RespawnBeacon createRespawnBeacon(int x, int y, int size, String team);
    GroundObject createGroundObject(int x, int y, int width, int height, GroundObjectStrategy strategy, Color color);
}
