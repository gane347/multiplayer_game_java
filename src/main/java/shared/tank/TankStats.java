package shared.tank;

public final class TankStats {
    private static final int MIN_SPEED = 1;

    private int movementSpeed;
    private float opacity = 1f;

    public TankStats(Tank tank) {
        this.movementSpeed = tank.getMovementSpeed();
    }

    public int getMovementSpeed() { return movementSpeed; }

    public void setMovementSpeed(int movementSpeed) {
        this.movementSpeed = Math.max(MIN_SPEED, movementSpeed);
    }

    public float getOpacity() { return opacity; }

    public void setOpacity(float opacity) {
        this.opacity = Math.max(0f, Math.min(1f, opacity));
    }
}
