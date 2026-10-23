package shared.tank;

public final class LightTank extends Tank {
    LightTank() { }
    @Override public String getType() { return "light"; }
    @Override public int getWeight() { return 20; }
}
