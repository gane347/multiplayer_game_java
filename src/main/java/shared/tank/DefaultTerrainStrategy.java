package shared.tank;

public final class DefaultTerrainStrategy implements TerrainStrategy {
    @Override
    public double calculateSpeed(double baseSpeed) {
        return baseSpeed;
    }

    @Override
    public float getOpacity() {
        return 1f;
    }
}
