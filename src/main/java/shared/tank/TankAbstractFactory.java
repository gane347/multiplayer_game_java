package shared.tank;

import java.util.List;

/** Abstract Factory for a family of team-specific tank products. */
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

    default List<String> getTankTypes() {
        return List.of("light", "medium", "heavy");
    }
}
