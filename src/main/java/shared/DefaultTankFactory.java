package shared;

import java.util.List;

public final class DefaultTankFactory implements TankFactory {

    private static final List<String> TYPES = List.of("light", "medium", "heavy");

    @Override
    public Tank createTank(String type) {
        if (type == null) {
            throw new IllegalArgumentException("Tank type cannot be null");
        }
        TankBuilder builder = switch (type) {
            case "light" -> new LightTankBuilder();
            case "medium" -> new MediumTankBuilder();
            case "heavy" -> new HeavyTankBuilder();
            default -> throw new IllegalArgumentException("Unknown tank type: " + type);
        };
        return construct(builder);
    }

    @Override
    public List<String> getTankTypes() {
        return TYPES;
    }

    private Tank construct(TankBuilder builder) {
        return builder.startNew()
                .assembleBody()
                .addParts()
                .addWeapons()
                .build();
    }
}