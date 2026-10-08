package shared;

public final class LightTank extends Tank {

    public LightTank() {
        super(70, 3, 20);
    }

    @Override
    public String getType() {
        return "light";
    }
}