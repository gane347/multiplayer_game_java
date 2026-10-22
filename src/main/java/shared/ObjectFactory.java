package shared;

public interface ObjectFactory {
    MapObjects createObject(String type, int x, int y, int width, int height, String team);
}
