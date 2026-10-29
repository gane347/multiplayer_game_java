package shared.tank;

public final class IceTerrainStrategy implements TerrainStrategy {
    @Override
    public double calculateSpeed(double baseSpeed) {
        return baseSpeed * 1.2;
    }

    @Override
    public float getOpacity() {
        return 1f;
    }
}
