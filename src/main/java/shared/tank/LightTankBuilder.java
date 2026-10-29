package shared.tank;

public final class LightTankBuilder extends TankBuilder {
    @Override
    protected Tank createEmptyTank() {
        return new LightTank();
    }

    @Override
    public TankBuilder assembleBody() {
        current().setBody("Light hull", 70, 20);
        return this;
    }

    @Override
    public TankBuilder addParts() {
        current().setTracks("Fast tracks", 15, 40);
        current().setEngine(new DieselEngine());
        return this;
    }

    @Override
    public TankBuilder addWeapons() {
        current().setCannon("50mm cannon");
        return this;
    }
}
