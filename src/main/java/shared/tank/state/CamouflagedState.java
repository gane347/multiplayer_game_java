package shared.tank.state;

public final class CamouflagedState implements TankState {
    public static final String NAME = "camouflaged";
    static final long DURATION_MILLIS = 12_000;

    private final long endsAt = System.currentTimeMillis() + DURATION_MILLIS;

    @Override public String getName() { return NAME; }
    @Override public boolean canMove() { return true; }
    @Override public boolean canFire() { return true; }
    @Override public boolean canCapture() { return false; }
    @Override public boolean canBeHit() { return true; }
    @Override public boolean canPickUp() { return true; }
    @Override public double speedMultiplier() { return 1.5; }
    @Override public float visibility() { return 0.25f; }

    @Override
    public long millisLeft() {
        return Math.max(0, endsAt - System.currentTimeMillis());
    }

    @Override
    public void fired(TankContext tank) {
        tank.setState(new AliveState());
    }

    @Override
    public void camouflagePicked(TankContext tank) {
        tank.setState(new CamouflagedState());   // starts the 12 s again
    }

    @Override
    public void useMedkit(TankContext tank) {
        if (!tank.isFullHealth() && tank.takeMedkit()) {
            tank.setState(new HealingState());
        }
    }

    @Override
    public void update(TankContext tank) {
        if (millisLeft() == 0) {
            tank.setState(new AliveState());
        }
    }
}
