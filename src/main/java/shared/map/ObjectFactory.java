package shared.map;

public interface ObjectFactory {
    MapObject createObject(String type, int x, int y, int width, int height, String team);
}
