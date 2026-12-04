package shared.tank.state;

public final class AliveState implements TankState {
    public static final String NAME = "alive";

    @Override public String getName() { return NAME; }
    @Override public boolean canMove() { return true; }
    @Override public boolean canFire() { return true; }
    @Override public boolean canCapture() { return true; }
    @Override public boolean canBeHit() { return true; }
    @Override public boolean canPickUp() { return true; }
    @Override public double speedMultiplier() { return 1.0; }
    @Override public float visibility() { return 1f; }

    @Override
    public void useMedkit(TankContext tank) {
        if (!tank.isFullHealth() && tank.takeMedkit()) {
            tank.setState(new HealingState());
        }
    }

    @Override
    public void camouflagePicked(TankContext tank) {
        tank.setState(new CamouflagedState());
    }
}
