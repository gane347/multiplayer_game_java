package shared.tank;

public final class GasTurbineEngine implements Engine {
    @Override public String getType() { return "turbine"; }
    @Override public String getName() { return "Gas turbine"; }
    @Override public int getHorsepower() { return 900; }
}
