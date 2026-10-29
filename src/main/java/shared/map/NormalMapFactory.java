package shared.map;

import java.awt.Color;

import shared.tank.TerrainStrategy;

public class NormalMapFactory implements MapObjectFactory {

    @Override
    public Wall createWall(int x, int y, int width, int height) {
        return new Wall(x, y, width, height);
    }

    @Override
    public Base createBase(int x, int y, int size, String team) {
        return new Base(x, y, size, team);
    }

    @Override
    public RespawnBeacon createRespawnBeacon(
            int x, int y, int size, String team) {

        return new RespawnBeacon(x, y, size, team);
    }

    @Override
    public GroundObject createGroundObject(
        int x, int y, int width, int height, TerrainStrategy terrain, Color color) {
            
        return new GroundObject(x, y, width, height, terrain, color);
    }
}
