package shared.tank.state;

public interface TankState {

    String getName();

    boolean canMove();
    boolean canFire();
    boolean canCapture();
    boolean canBeHit();
    boolean canPickUp();

    double speedMultiplier();

    float visibility();

    default long millisLeft() {
        return 0;
    }

    default void useMedkit(StateManager manager) {
    }

    default void camouflagePicked(StateManager manager) {
    }

    default void fired(StateManager manager) {
    }

    default void destroyed(StateManager manager) {
        manager.changeState(StateManager.StateType.DEAD);
    }

    default void update(StateManager manager) {
    }
}
