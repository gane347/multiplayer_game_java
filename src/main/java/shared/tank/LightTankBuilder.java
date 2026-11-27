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
        // fast reload, low damage, short range
        current().setCannon(new Cannon("50mm cannon", 8, 350, 260, 600, 2, 0, 0));
        return this;
    }
}
