package shared.tank.state;

public final class EliminatedState implements TankState {

    @Override public String getName() { return "eliminated"; }
    @Override public boolean canMove() { return false; }
    @Override public boolean canFire() { return false; }
    @Override public boolean canCapture() { return false; }
    @Override public boolean canBeHit() { return false; }
    @Override public boolean canPickUp() { return false; }
    @Override public double speedMultiplier() { return 0; }
    @Override public float visibility() { return 0f; }

    @Override
    public void destroyed(StateManager manager) {
        // nothing can happen any more
    }
}
