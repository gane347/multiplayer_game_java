package shared.tank;

public final class WaterTerrainStrategy implements TerrainStrategy {
    @Override
    public double calculateSpeed(double baseSpeed) {
        return baseSpeed * 0.6;
    }

    @Override
    public float getOpacity() {
        return 1f;
    }
}
