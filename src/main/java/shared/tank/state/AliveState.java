package shared.tank.state;
import shared.tank.state.StateManager.StateType;

public final class AliveState implements TankState {
    @Override public String getName() { return "alive"; }
    @Override public boolean canMove() { return true; }
    @Override public boolean canFire() { return true; }
    @Override public boolean canCapture() { return true; }
    @Override public boolean canBeHit() { return true; }
    @Override public boolean canPickUp() { return true; }
    @Override public double speedMultiplier() { return 1.0; }
    @Override public float visibility() { return 1f; }

    @Override
    public void useMedkit(StateManager manager) {
        if (!manager.getTank().isFullHealth() && manager.getTank().takeMedkit()) {
            manager.changeState(StateType.HEALING);
        }
    }

    @Override
    public void camouflagePicked(StateManager manager) {
        manager.changeState(StateType.CAMOUFLAGED);
    }
}
