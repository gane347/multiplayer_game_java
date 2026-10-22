package shared.tank;

/**
 * Concrete Abstract Factory that creates the blue team's family of tanks.
 * Tank specifications are assembled by the existing tank builders; this
 * factory assigns the team identity to every product it creates.
 */
public final class BlueTankAbstractFactory implements TankAbstractFactory {
    @Override
    public Tank createLightTank() {
        return assignTeam(new LightTankBuilder().startNew().assembleBody().addParts().addWeapons().build());
    }

    @Override
    public Tank createMediumTank() {
        return assignTeam(new MediumTankBuilder().startNew().assembleBody().addParts().addWeapons().build());
    }

    @Override
    public Tank createHeavyTank() {
        return assignTeam(new HeavyTankBuilder().startNew().assembleBody().addParts().addWeapons().build());
    }

    private Tank assignTeam(Tank tank) {
        tank.setFactoryTeam("blue");
        return tank;
    }
}
