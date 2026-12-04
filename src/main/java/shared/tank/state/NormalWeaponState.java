package shared.tank.state;

public final class NormalWeaponState implements WeaponState {
    public static final String NAME = "normal";

    @Override public String getName() { return NAME; }
    @Override public double reloadMultiplier() { return 1.0; }
}
