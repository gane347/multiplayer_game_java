package shared.tank.state;

public final class NormalWeaponState implements WeaponState {

    @Override public String getName() { return "normal"; }
    @Override public double reloadMultiplier() { return 1.0; }
}
