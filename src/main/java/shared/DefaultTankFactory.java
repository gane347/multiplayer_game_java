package shared;

import java.util.List;

public final class DefaultTankFactory implements TankFactory {

    private static final List<String> TYPES =
            List.of("light", "medium", "heavy");

    @Override
    public Tank createTank(String type) {

        return switch (type) {
            case "light" -> new LightTank();
            case "medium" -> new MediumTank();
            case "heavy" -> new HeavyTank();

            default -> throw new IllegalArgumentException(
                    "Unknown tank type: " + type
            );
        };
    }

    @Override
    public List<String> getTankTypes() {
        return TYPES;
    }
}