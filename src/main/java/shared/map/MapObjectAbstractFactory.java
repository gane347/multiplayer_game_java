package shared.map;

import shared.artifact.ArtifactFactory;
import shared.tank.TankFactory;

public interface MapObjectAbstractFactory {

    ArtifactFactory createArtifactFactory();

    ObjectFactory createObjectFactory();

    TankFactory createTankFactory();
}
