package shared.tank.state;

public final class RapidFireState implements WeaponState {
    public static final String NAME = "rapid";
    static final long DURATION_MILLIS = 8000;

    private final long endsAt = System.currentTimeMillis() + DURATION_MILLIS;

    @Override public String getName() { return NAME; }
    @Override public double reloadMultiplier() { return 0.5; }

    @Override
    public long millisLeft() {
        return Math.max(0, endsAt - System.currentTimeMillis());
    }

    @Override
    public void tankDestroyed(TankContext tank) {
        tank.setWeaponState(new NormalWeaponState());
    }

    @Override
    public void update(TankContext tank) {
        if (millisLeft() == 0) {
            tank.setWeaponState(new NormalWeaponState());
        }
    }
}
