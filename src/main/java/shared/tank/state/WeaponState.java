package shared.tank.state;

public interface WeaponState {

    String getName();

    double reloadMultiplier();

    default long millisLeft() {
        return 0;
    }

    default void ammoBoxPicked(TankContext tank) {
        tank.setWeaponState(new RapidFireState());
    }

    default void tankDestroyed(TankContext tank) {
    }

    default void update(TankContext tank) {
    }

    static WeaponState named(String name) {
        return RapidFireState.NAME.equals(name) ? new RapidFireState() : new NormalWeaponState();
    }
}
