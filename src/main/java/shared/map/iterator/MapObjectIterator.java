package shared.map.iterator;

import shared.map.MapObject;

public interface MapObjectIterator {
    boolean hasNext();

    MapObject next();
}
