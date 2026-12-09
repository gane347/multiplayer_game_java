package shared.tank.state;

public interface TankActions {

    boolean isFullHealth();

    void heal(int percentOfMax);

    void addMedkit();

    boolean takeMedkit();

    boolean hasBaseToRespawnAt();

    void respawnAtBase();

    void tankStateChanged(StateManager states);

    void weaponStateChanged(StateManager states);
}
