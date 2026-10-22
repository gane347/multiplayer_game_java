package shared.tank;

public final class MediumTank extends Tank {
    MediumTank() { }
    @Override public String getType() { return "medium"; }
    @Override public int getWeight() { return 35; }
}
