package shared.map;

import shared.artifact.ArtifactFactory;
import shared.artifact.DefaultArtifactFactory;
import shared.tank.DefaultTankFactory;
import shared.tank.TankFactory;

public final class DefaultMapObjectAbstractFactory
        implements MapObjectAbstractFactory {

    @Override
    public ArtifactFactory createArtifactFactory() {
        return new DefaultArtifactFactory();
    }

    @Override
    public ObjectFactory createObjectFactory() {
        return new DefaultObjectFactory();
    }

    @Override
    public TankFactory createTankFactory() {
        return new DefaultTankFactory();
    }
}
