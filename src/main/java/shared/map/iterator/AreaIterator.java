package shared.map.iterator;

import java.awt.Rectangle;
import java.util.List;
import java.util.NoSuchElementException;

import shared.map.MapObject;

public final class AreaIterator implements MapObjectIterator {
    private final List<MapObject> objects;
    private final Rectangle area;
    private int index;

    public AreaIterator(List<MapObject> objects, Rectangle area) {
        this.objects = objects;
        this.area = area;
    }

    @Override
    public boolean hasNext() {
        while (index < objects.size() && !isInArea(objects.get(index))) {
            index++;
        }
        return index < objects.size();
    }

    @Override
    public MapObject next() {
        if (!hasNext()) {
            throw new NoSuchElementException();
        }
        return objects.get(index++);
    }

    private boolean isInArea(MapObject object) {
        return area.intersects(new Rectangle(object.getX(), object.getY(), object.getWidth(), object.getHeight()));
    }
}
