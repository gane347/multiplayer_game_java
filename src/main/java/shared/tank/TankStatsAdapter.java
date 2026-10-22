package shared.tank;

public final class TankStatsAdapter implements TankStats {
    private static final double MIN_SPEED = 0.1;

    private final Tank tank;
    private double speedChange;
    private float opacity = 1f;

    public TankStatsAdapter(Tank tank) {
        this.tank = tank;
    }

    @Override
    public double getMovementSpeed() {
        return Math.max(MIN_SPEED, tank.getMovementSpeed() + speedChange);
    }

    @Override
    public void setMovementSpeed(double movementSpeed) {
        speedChange = Math.max(MIN_SPEED, movementSpeed) - tank.getMovementSpeed();
    }

    @Override
    public float getOpacity() {
        return opacity;
    }

    @Override
    public void setOpacity(float opacity) {
        this.opacity = Math.max(0f, Math.min(1f, opacity));
    }
}
