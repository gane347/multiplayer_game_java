package shared.map;

import shared.tank.TankStats;

public final class IceTile implements GroundObjectStrategy {
    @Override
    public void modifyStats(TankStats stats) {
        stats.setMovementSpeed(stats.getMovementSpeed() * 1.2);
    }
}
