package shared.map.iterator;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import shared.map.MapObject;

public final class SpatialGrid implements MapObjectCollection {
    private final int cellSize;
    private final int columns;
    private final int rows;
    private final List<MapObject>[][] cells;

    @SuppressWarnings("unchecked")
    public SpatialGrid(List<MapObject> objects, int width, int height, int cellSize) {
        this.cellSize = cellSize;
        this.columns = (width + cellSize - 1) / cellSize;
        this.rows = (height + cellSize - 1) / cellSize;
        this.cells = new List[columns][rows];
        for (int column = 0; column < columns; column++) {
            for (int row = 0; row < rows; row++) {
                cells[column][row] = new ArrayList<>();
            }
        }
        for (MapObject object : objects) {
            for (int column = columnOf(object.getX()); column <= columnOf(object.getX() + object.getWidth() - 1); column++) {
                for (int row = rowOf(object.getY()); row <= rowOf(object.getY() + object.getHeight() - 1); row++) {
                    cells[column][row].add(object);
                }
            }
        }
    }

    @Override
    public MapObjectIterator createIterator() {
        return createAreaIterator(new Rectangle(0, 0, columns * cellSize, rows * cellSize));
    }

    public MapObjectIterator createAreaIterator(Rectangle area) {
        return new AreaIterator(this, area);
    }

    int columnOf(int x) {
        return Math.max(0, Math.min(columns - 1, Math.floorDiv(x, cellSize)));
    }

    int rowOf(int y) {
        return Math.max(0, Math.min(rows - 1, Math.floorDiv(y, cellSize)));
    }

    List<MapObject> cell(int column, int row) {
        return cells[column][row];
    }
}
