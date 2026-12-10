package shared.map.iterator;

import java.util.List;
import java.util.NoSuchElementException;

import shared.map.MapObject;

public final class TypeFilterIterator implements MapObjectIterator {
    private final List<MapObject> objects;
    private final Class<? extends MapObject> type;
    private int index;

    public TypeFilterIterator(List<MapObject> objects, Class<? extends MapObject> type) {
        this.objects = objects;
        this.type = type;
    }

    @Override
    public boolean hasNext() {
        while (index < objects.size() && !type.isInstance(objects.get(index))) {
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
}
