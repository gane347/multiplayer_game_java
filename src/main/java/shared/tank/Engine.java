package shared.tank;

import java.util.List;

public interface Engine {
    List<String> TYPES = List.of("diesel", "turbine", "electric");

    String getType();

    String getName();

    int getHorsepower();

    default Engine copy() {
        return create(getType());
    }

    default int calculateSpeed(int tankWeightTons) {
        return Math.max(1, Math.round(getHorsepower() / (tankWeightTons * 10f)));
    }

    static Engine create(String type) {
        return switch (type) {
            case "diesel" -> new DieselEngine();
            case "turbine" -> new GasTurbineEngine();
            case "electric" -> new ElectricEngine();
            default -> throw new IllegalArgumentException("Unknown engine type: " + type);
        };
    }
}
