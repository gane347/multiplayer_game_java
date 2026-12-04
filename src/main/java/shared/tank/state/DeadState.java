package shared.tank.state;

public final class DeadState implements TankState {
    public static final String NAME = "dead";
    static final long RESPAWN_MILLIS = 5000;

    private final long respawnAt = System.currentTimeMillis() + RESPAWN_MILLIS;

    @Override public String getName() { return NAME; }
    @Override public boolean canMove() { return false; }
    @Override public boolean canFire() { return false; }
    @Override public boolean canCapture() { return false; }
    @Override public boolean canBeHit() { return false; }
    @Override public boolean canPickUp() { return false; }
    @Override public double speedMultiplier() { return 0; }
    @Override public float visibility() { return 0f; }

    @Override
    public long millisLeft() {
        return Math.max(0, respawnAt - System.currentTimeMillis());
    }

    @Override
    public void destroyed(TankContext tank) {
        // already destroyed
    }

    @Override
    public void update(TankContext tank) {
        if (!tank.hasBaseToRespawnAt()) {
            tank.setState(new EliminatedState());
        } else if (millisLeft() == 0) {
            tank.respawnAtBase();
            tank.setState(new AliveState());
        }
    }
}
