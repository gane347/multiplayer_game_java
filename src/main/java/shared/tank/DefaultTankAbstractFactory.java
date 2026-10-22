package shared.tank;

public final class DefaultTankAbstractFactory implements TankAbstractFactory {
    @Override public Tank createLightTank() { return new LightTank(); }
    @Override public Tank createMediumTank() { return new MediumTank(); }
    @Override public Tank createHeavyTank() { return new HeavyTank(); }
}
