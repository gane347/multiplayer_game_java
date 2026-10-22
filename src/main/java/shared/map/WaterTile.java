package shared.map;

import shared.tank.TankStats;

public final class WaterTile implements GroundObjectStrategy {
    @Override
    public void modifyStats(TankStats stats) {
        stats.setMovementSpeed(stats.getMovementSpeed() * 0.6);
    }
}
