package shared.map;

import shared.tank.TankStats;

public final class MudTile implements GroundObjectStrategy {
    @Override
    public void modifyStats(TankStats stats) {
        stats.setMovementSpeed(stats.getMovementSpeed() * 0.3);
    }
}
