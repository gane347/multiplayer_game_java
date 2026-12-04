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

    default void useMedkit(TankContext tank) {
    }

    default void camouflagePicked(TankContext tank) {
    }

    default void fired(TankContext tank) {
    }

    default void destroyed(TankContext tank) {
        tank.setState(new DeadState());
    }

    default void update(TankContext tank) {
    }

    static TankState named(String name) {
        return switch (name) {
            case HealingState.NAME -> new HealingState();
            case CamouflagedState.NAME -> new CamouflagedState();
            case DeadState.NAME -> new DeadState();
            case EliminatedState.NAME -> new EliminatedState();
            default -> new AliveState();
        };
    }
}
