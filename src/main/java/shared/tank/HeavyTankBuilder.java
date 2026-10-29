package shared.tank;

public final class HeavyTankBuilder extends TankBuilder {
    @Override
    protected Tank createEmptyTank() {
        return new HeavyTank();
    }

    @Override
    public TankBuilder assembleBody() {
        current().setBody("Heavy armoured hull", 150, 30);
        return this;
    }

    @Override
    public TankBuilder addParts() {
        current().setTracks("Wide heavy tracks", 50, 50);
        current().setEngine(new DieselEngine());
        return this;
    }

    @Override
    public TankBuilder addWeapons() {
        current().setCannon("120mm cannon");
        return this;
    }
}
