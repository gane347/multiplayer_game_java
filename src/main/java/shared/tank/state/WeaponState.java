package shared.tank.state;

public interface WeaponState {

    String getName();

    double reloadMultiplier();

    default long millisLeft() {
        return 0;
    }

    default void ammoBoxPicked(StateManager manager) {
        manager.changeWeaponState(StateManager.WeaponType.RAPID_FIRE);
    }

    default void tankDestroyed(StateManager manager) {
    }

    default void update(StateManager manager) {
    }
}
