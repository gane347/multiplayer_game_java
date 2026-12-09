package shared.tank.state;

import shared.tank.state.StateManager.StateType;

public final class HealingState implements TankState {
    static final long STEP_MILLIS = 500;
    static final int STEPS = 6;
    static final int PERCENT_PER_STEP = 10;

    private final long startedAt = System.currentTimeMillis();
    private int stepsDone;

    @Override public String getName() { return "healing"; }
    @Override public boolean canMove() { return false; }
    @Override public boolean canFire() { return false; }
    @Override public boolean canCapture() { return true; }
    @Override public boolean canBeHit() { return true; }
    @Override public boolean canPickUp() { return false; }
    @Override public double speedMultiplier() { return 0; }
    @Override public float visibility() { return 1f; }

    @Override
    public long millisLeft() {
        return Math.max(0, startedAt + STEP_MILLIS * STEPS - System.currentTimeMillis());
    }

    @Override
    public void update(StateManager manager) {
        TankActions tank = manager.getTank();
        long stepsDue = Math.min(STEPS, (System.currentTimeMillis() - startedAt) / STEP_MILLIS);
        while (stepsDone < stepsDue && !tank.isFullHealth()) {
            tank.heal(PERCENT_PER_STEP);
            stepsDone++;
        }
        if (tank.isFullHealth() || stepsDue >= STEPS) {
            manager.changeState(StateType.ALIVE);
        }
    }
}
