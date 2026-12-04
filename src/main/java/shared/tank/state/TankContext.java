package shared.tank.state;

public interface TankContext {

    TankState getState();

    void setState(TankState next);

    WeaponState getWeaponState();

    void setWeaponState(WeaponState next);

    boolean isFullHealth();

    void heal(int percentOfMax);

    void addMedkit();

    boolean takeMedkit();

    boolean hasBaseToRespawnAt();

    void respawnAtBase();
}
