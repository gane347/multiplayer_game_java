package shared.tank;

public final class DieselEngine implements Engine {
    @Override public String getType() { return "diesel"; }
    @Override public String getName() { return "Diesel"; }
    @Override public int getHorsepower() { return 600; }
}
