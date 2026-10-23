package shared.tank;

public final class ElectricEngine implements Engine {
    @Override public String getType() { return "electric"; }
    @Override public String getName() { return "Electric"; }
    @Override public int getHorsepower() { return 500; }

    @Override
    public int calculateSpeed(int tankWeightTons) {
        return Math.max(2, Engine.super.calculateSpeed(tankWeightTons));
    }
}
