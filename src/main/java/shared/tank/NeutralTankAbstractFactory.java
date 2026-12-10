package shared.tank;

import java.util.Map;

/**
 * Concrete Abstract Factory that creates the neutral faction's family of tanks.
 * Tank specifications are assembled by the existing tank builders; this
 * factory assigns the team identity to every product it creates.
 */
public final class NeutralTankAbstractFactory implements TankAbstractFactory {
    private final Map<String, Tank> prototypes = Map.of(
        "light", construct(new LightTankBuilder()),
        "medium", construct(new MediumTankBuilder()),
        "heavy", construct(new HeavyTankBuilder())
    );

    @Override
    public Tank createLightTank() {
        Tank prototype = prototypes.get("light");
        return assignTeam(prototype.clone());
    }

    @Override
    public Tank createMediumTank() {
        Tank prototype = prototypes.get("medium");
        return assignTeam(prototype.clone());
    }

    @Override
    public Tank createHeavyTank() {
        Tank prototype = prototypes.get("heavy");
        return assignTeam(prototype.clone());
    }

    private Tank assignTeam(Tank tank) {
        tank.setFactoryTeam("neutral");
        return tank;
    }

    private Tank construct(TankBuilder builder) {
        return builder.startNew()
                .assembleBody()
                .addParts()
                .addWeapons()
                .build();
    }
}
