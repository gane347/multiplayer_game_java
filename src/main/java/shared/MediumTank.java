package shared;

public final class MediumTank extends Tank {

    public MediumTank() {
        super(100, 2, 24);
    }

    @Override
    public String getType() {
        return "medium";
    }
}