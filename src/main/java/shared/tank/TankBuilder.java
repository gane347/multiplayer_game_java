package shared.tank;

public abstract class TankBuilder {
    private Tank tank;

    public TankBuilder startNew() {
        tank = createEmptyTank();
        return this;
    }

    public abstract TankBuilder assembleBody();

    public abstract TankBuilder addParts();

    public abstract TankBuilder addWeapons();

    public Tank build() {
        Tank finished = current();
        if (!finished.isComplete()) {
            throw new IllegalStateException("The " + finished.getType() + " tank is missing a part");
        }
        tank = null;
        return finished;
    }

    protected abstract Tank createEmptyTank();

    protected Tank current() {
        if (tank == null) {
            throw new IllegalStateException("Call startNew() before building a tank");
        }
        return tank;
    }
}
