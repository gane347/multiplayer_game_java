package shared;

public interface MapObjectAbstractFactory {

    ArtifactFactory createArtifactFactory();

    ObjectFactory createObjectFactory();

    TankFactory createTankFactory();
}
