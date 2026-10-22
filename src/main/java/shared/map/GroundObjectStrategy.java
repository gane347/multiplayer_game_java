package shared.map;

import shared.tank.TankStats;

public interface GroundObjectStrategy {
    void modifyStats(TankStats stats);
}
