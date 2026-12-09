package shared.tank.state;

import shared.tank.state.StateManager.StateType;

public final class DeadState implements TankState {
    static final long RESPAWN_MILLIS = 5000;

    private final long respawnAt = System.currentTimeMillis() + RESPAWN_MILLIS;

    @Override public String getName() { return "dead"; }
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
    public void destroyed(StateManager manager) {
        // already destroyed
    }

    @Override
    public void update(StateManager manager) {
        TankActions tank = manager.getTank();
        if (!tank.hasBaseToRespawnAt()) {
            manager.changeState(StateType.ELIMINATED);
        } else if (millisLeft() == 0) {
            tank.respawnAtBase();
            manager.changeState(StateType.ALIVE);
        }
    }
}
