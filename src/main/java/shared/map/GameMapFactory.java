package shared.map;

import java.util.Locale;

import shared.map.maps.ClassicMap;
import shared.map.maps.IcefieldMap;
import shared.map.maps.RuinsMap;

public final class GameMapFactory {
    public static final String MAP_PROPERTY = "game.map";

    private GameMapFactory() {
    }

    public static String getMapName() {
        return System.getProperty(MAP_PROPERTY, "classic").toLowerCase(Locale.ROOT);
    }

    public static AbstractMap create() {
        String mapName = getMapName();
        return switch (mapName) {
            case "classic" -> new ClassicMap();
            case "icefield" -> new IcefieldMap();
            case "ruins" -> new RuinsMap();
            default -> throw new IllegalArgumentException("Unknown game map: " + mapName);
        };
    }
}
