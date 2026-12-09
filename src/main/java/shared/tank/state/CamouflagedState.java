package shared.tank.state;
import shared.tank.state.StateManager.StateType;

public final class CamouflagedState implements TankState {
    static final long DURATION_MILLIS = 12_000;

    private final long endsAt = System.currentTimeMillis() + DURATION_MILLIS;

    @Override public String getName() { return "camouflaged"; }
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
    public void fired(StateManager manager) {
        manager.changeState(StateType.ALIVE);
    }

    @Override
    public void camouflagePicked(StateManager manager) {
        manager.changeState(StateType.CAMOUFLAGED);   // a new CamouflagedState: the 12 s start again
    }

    @Override
    public void useMedkit(StateManager manager) {
        if (!manager.getTank().isFullHealth() && manager.getTank().takeMedkit()) {
            manager.changeState(StateType.HEALING);
        }
    }

    @Override
    public void update(StateManager manager) {
        if (millisLeft() == 0) {
            manager.changeState(StateType.ALIVE);
        }
    }
}
