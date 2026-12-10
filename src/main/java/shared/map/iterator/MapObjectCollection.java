package shared.map.iterator;

import java.awt.Rectangle;

import shared.map.MapObject;

public interface MapObjectCollection {
    MapObjectIterator createTypeIterator(Class<? extends MapObject> type);

    MapObjectIterator createAreaIterator(Rectangle area);
}
