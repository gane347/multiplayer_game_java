package shared.map.iterator;

import java.awt.Rectangle;
import java.util.List;
import java.util.NoSuchElementException;

import shared.map.MapObject;

public final class AreaIterator implements MapObjectIterator {
    private final SpatialGrid grid;
    private final Rectangle area;
    private final int firstColumn;
    private final int lastColumn;
    private final int lastRow;
    private final int firstRow;
    private int column;
    private int row;
    private int index;
    private MapObject nextObject;

    public AreaIterator(SpatialGrid grid, Rectangle area) {
        this.grid = grid;
        this.area = area;
        this.firstColumn = grid.columnOf(area.x);
        this.lastColumn = grid.columnOf(area.x + area.width - 1);
        this.firstRow = grid.rowOf(area.y);
        this.lastRow = grid.rowOf(area.y + area.height - 1);
        this.column = firstColumn;
        this.row = firstRow;
    }

    @Override
    public boolean hasNext() {
        if (nextObject == null) {
            nextObject = findNext();
        }
        return nextObject != null;
    }

    @Override
    public MapObject next() {
        if (!hasNext()) {
            throw new NoSuchElementException();
        }
        MapObject result = nextObject;
        nextObject = null;
        return result;
    }

    private MapObject findNext() {
        while (row <= lastRow) {
            List<MapObject> cell = grid.cell(column, row);
            while (index < cell.size()) {
                MapObject candidate = cell.get(index++);
                if (isFirstCellOf(candidate) && isInArea(candidate)) {
                    return candidate;
                }
            }
            index = 0;
            column++;
            if (column > lastColumn) {
                column = firstColumn;
                row++;
            }
        }
        return null;
    }

    private boolean isFirstCellOf(MapObject object) {
        return column == Math.max(grid.columnOf(object.getX()), firstColumn)
                && row == Math.max(grid.rowOf(object.getY()), firstRow);
    }

    private boolean isInArea(MapObject object) {
        return area.intersects(new Rectangle(object.getX(), object.getY(), object.getWidth(), object.getHeight()));
    }
}
