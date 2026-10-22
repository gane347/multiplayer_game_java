package shared.map;

import shared.tank.TankStats;

public final class BushTile implements GroundObjectStrategy {
    private static final float BUSH_OPACITY = 0.4f;

    @Override
    public void modifyStats(TankStats stats) {
        stats.setOpacity(BUSH_OPACITY);
    }
}
