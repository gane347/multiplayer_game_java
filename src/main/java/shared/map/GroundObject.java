package shared.map;

import java.awt.Color;

import shared.tank.TankStats;

public final class GroundObject extends MapObject {
    private GroundObjectStrategy strategy;
    private final Color color;

    public GroundObject(
        int x, int y, int width, int height, GroundObjectStrategy strategy, Color color) {
            
        super(x, y, width, height);
        this.strategy = strategy == null ? new DefaultTile() : strategy;
        this.color = color;
    }

    public void setStrategy(GroundObjectStrategy strategy) {
        this.strategy = strategy == null ? new DefaultTile() : strategy;
    }

    public GroundObjectStrategy getStrategy() {
        return strategy;
    }

    public void setPlayerEffects(TankStats stats) {
        strategy.modifyStats(stats);
    }

    @Override
    public Color getColor() { return color; }
}
