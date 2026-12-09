package shared.tank.state;

import shared.tank.state.StateManager.WeaponType;

public final class RapidFireState implements WeaponState {
    static final long DURATION_MILLIS = 8000;

    private final long endsAt = System.currentTimeMillis() + DURATION_MILLIS;

    @Override public String getName() { return "rapid_fire"; }
    @Override public double reloadMultiplier() { return 0.5; }

    @Override
    public long millisLeft() {
        return Math.max(0, endsAt - System.currentTimeMillis());
    }

    @Override
    public void tankDestroyed(StateManager manager) {
        manager.changeWeaponState(WeaponType.NORMAL);
    }

    @Override
    public void update(StateManager manager) {
        if (millisLeft() == 0) {
            manager.changeWeaponState(WeaponType.NORMAL);
        }
    }
}
