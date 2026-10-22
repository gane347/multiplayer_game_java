package shared.tank;

import java.util.List;
import java.util.Map;

public final class DefaultTankFactory implements TankFactory {

    private final Map<String, Tank> prototypes = Map.of(
        "light", construct(new LightTankBuilder()),
        "medium", construct(new MediumTankBuilder()),
        "heavy", construct(new HeavyTankBuilder())
    );

    @Override
    public Tank createTank(String type) {
        Tank prototype = prototypes.get(type);
        if (prototype == null) {
            throw new IllegalArgumentException("Unknown tank type: " + type);
        }
        return prototype.makeCopy();
    }

    @Override
    public List<String> getTankTypes() {
        return List.copyOf(prototypes.keySet());
    }

    private Tank construct(TankBuilder builder) {
        return builder.startNew()
                .assembleBody()
                .addParts()
                .addWeapons()
                .build();
    }
}