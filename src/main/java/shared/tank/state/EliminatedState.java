package shared.tank.state;

public final class EliminatedState implements TankState {
    public static final String NAME = "eliminated";

    @Override public String getName() { return NAME; }
    @Override public boolean canMove() { return false; }
    @Override public boolean canFire() { return false; }
    @Override public boolean canCapture() { return false; }
    @Override public boolean canBeHit() { return false; }
    @Override public boolean canPickUp() { return false; }
    @Override public double speedMultiplier() { return 0; }
    @Override public float visibility() { return 0f; }

    @Override
    public void destroyed(TankContext tank) {
        // nothing can happen any more
    }
}
