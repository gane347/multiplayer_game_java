package shared.tank;

public final class MediumTankBuilder extends TankBuilder {
    @Override
    protected Tank createEmptyTank() {
        return new MediumTank();
    }

    @Override
    public TankBuilder assembleBody() {
        current().setBody("Medium hull", 100, 24);
        return this;
    }

    @Override
    public TankBuilder addParts() {
        current().setTracks("Standard tracks", 20, 50);
        current().setEngine(new DieselEngine());
        return this;
    }

    @Override
    public TankBuilder addWeapons() {
        // slower reload, long range
        current().setCannon(new Cannon("75mm cannon", 22, 1000, 650, 700, 3, 0, 0));
        return this;
    }
}
