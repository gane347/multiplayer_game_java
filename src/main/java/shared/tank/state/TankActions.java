package shared.tank.state;

public interface TankActions {

    boolean isFullHealth();

    void heal(int percentOfMax);

    void addMedkit();

    void addRewindCharge();

    boolean takeMedkit();

    boolean hasBaseToRespawnAt();

    void respawnAtBase();

    void tankStateChanged(StateManager states);

    void weaponStateChanged(StateManager states);
}
