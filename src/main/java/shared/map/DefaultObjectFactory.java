package shared.map;

public final class DefaultObjectFactory implements ObjectFactory {
    @Override
    public MapObjects createObject(String type, int x, int y, int width, int height, String team) {
        return switch (type) {
            case "wall" -> new Wall(x, y, width, height);
            case "base" -> new Base(x, y, width, height, team);
            case "respawnBeacon" -> new RespawnBeacon(x, y, width, height, team);
            default -> throw new IllegalArgumentException("Unknown map object type: " + type);
        };
    }
}
