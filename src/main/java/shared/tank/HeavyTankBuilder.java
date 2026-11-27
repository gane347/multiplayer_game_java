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
        // slow reload, long range, explodes on impact or at the end of its range
        current().setCannon(new Cannon("120mm cannon", 30, 2000, 560, 420, 4, 60, 30));
        return this;
    }
}
