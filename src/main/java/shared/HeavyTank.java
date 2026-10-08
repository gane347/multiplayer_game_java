package shared;

public final class HeavyTank extends Tank {

    public HeavyTank() {
        super(150, 1, 30);
    }

    @Override
    public String getType() {
        return "heavy";
    }
}