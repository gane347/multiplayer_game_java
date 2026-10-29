package shared.tank;

public final class BushTerrainStrategy implements TerrainStrategy {
    @Override
    public double calculateSpeed(double baseSpeed) {
        return baseSpeed;
    }

    @Override
    public float getOpacity() {
        return 0.4f;
    }
}
