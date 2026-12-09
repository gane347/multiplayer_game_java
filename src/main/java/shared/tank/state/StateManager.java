package shared.tank.state;

public final class StateManager {

    public enum StateType { ALIVE, HEALING, CAMOUFLAGED, DEAD, ELIMINATED }

    public enum WeaponType { NORMAL, RAPID_FIRE }

    private final TankActions tank;
    private TankState state;
    private WeaponState weapon;

    public StateManager(TankActions tank) {
        this.tank = tank;
        this.state = create(StateType.ALIVE);
        this.weapon = create(WeaponType.NORMAL);
    }

    public void changeState(StateType type) {
        state = create(type);
        tank.tankStateChanged(this);
    }

    public void changeWeaponState(WeaponType type) {
        weapon = create(type);
        tank.weaponStateChanged(this);
    }

    public TankState getState() {
        return state;
    }

    public WeaponState getWeaponState() {
        return weapon;
    }

    public TankActions getTank() {
        return tank;
    }

    public void useMedkit() {
        state.useMedkit(this);
    }

    public void camouflagePicked() {
        state.camouflagePicked(this);
    }

    public void ammoBoxPicked() {
        weapon.ammoBoxPicked(this);
    }

    public void fired() {
        state.fired(this);
    }

    public void destroyed() {
        state.destroyed(this);
        weapon.tankDestroyed(this);
    }

    public void update() {
        state.update(this);
        weapon.update(this);
    }

    public static TankState create(StateType type) {
        return switch (type) {
            case ALIVE -> new AliveState();
            case HEALING -> new HealingState();
            case CAMOUFLAGED -> new CamouflagedState();
            case DEAD -> new DeadState();
            case ELIMINATED -> new EliminatedState();
        };
    }

    public static WeaponState create(WeaponType type) {
        return switch (type) {
            case NORMAL -> new NormalWeaponState();
            case RAPID_FIRE -> new RapidFireState();
        };
    }

    public static TankState stateNamed(String name) {
        return create(StateType.valueOf(name.toUpperCase()));
    }

    public static WeaponState weaponStateNamed(String name) {
        return create(WeaponType.valueOf(name.toUpperCase()));
    }
}
