package shared.tank;

public interface TankAbstractFactory {
    Tank createLightTank();
    Tank createMediumTank();
    Tank createHeavyTank();

    default Tank createTank(String type) {
        if (type == null) {
            throw new IllegalArgumentException("Tank type cannot be null");
        }
        return switch (type.toLowerCase()) {
            case "light" -> createLightTank();
            case "medium" -> createMediumTank();
            case "heavy" -> createHeavyTank();
            default -> throw new IllegalArgumentException("Unknown tank type: " + type);
        };
    }
}
