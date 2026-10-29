package shared.tank;

public final class MudTerrainStrategy implements TerrainStrategy {
    @Override
    public double calculateSpeed(double baseSpeed) {
        return baseSpeed * 0.3;
    }

    @Override
    public float getOpacity() {
        return 1f;
    }
}
