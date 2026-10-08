package shared;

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
