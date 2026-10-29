package shared.map;

import java.awt.Color;

import shared.tank.BushTerrainStrategy;
import shared.tank.DefaultTerrainStrategy;
import shared.tank.IceTerrainStrategy;
import shared.tank.MudTerrainStrategy;
import shared.tank.WaterTerrainStrategy;

public final class DefaultObjectFactory implements ObjectFactory {
    @Override
    public MapObject createObject(String type, int x, int y, int width, int height, String team) {
        return switch (type) {
            case "wall" -> new Wall(x, y, width, height);
            case "base" -> new Base(x, y, width, height, team);
            case "respawnBeacon" -> new RespawnBeacon(x, y, width, height, team);
            case "defaultTile" -> new GroundObject(x, y, width, height, new DefaultTerrainStrategy(), new Color(225, 225, 215));
            case "water" -> new GroundObject(x, y, width, height, new WaterTerrainStrategy(), new Color(70, 140, 210));
            case "mud" -> new GroundObject(x, y, width, height, new MudTerrainStrategy(), new Color(110, 80, 50));
            case "bush" -> new GroundObject(x, y, width, height, new BushTerrainStrategy(), new Color(40, 120, 50));
            case "ice" -> new GroundObject(x, y, width, height, new IceTerrainStrategy(), new Color(200, 235, 245));
            default -> throw new IllegalArgumentException("Unknown map object type: " + type);
        };
    }
}
