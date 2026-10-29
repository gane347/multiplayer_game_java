package shared.tank;

public final class HeavyTank extends Tank {
    HeavyTank() { }
    @Override public String getType() { return "heavy"; }
    @Override public int getWeight() { return 60; }
}
