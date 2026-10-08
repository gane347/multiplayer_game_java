package shared;

public abstract class Tank {

    private final int maxHealth;
    private final int movementSpeed;
    private final int size;

    protected Tank(int maxHealth, int movementSpeed, int size) {
        this.maxHealth = maxHealth;
        this.movementSpeed = movementSpeed;
        this.size = size;
    }

    public int getMaxHealth() {
        return maxHealth;
    }

    public int getMovementSpeed() {
        return movementSpeed;
    }

    public int getSize() {
        return size;
    }

    public abstract String getType();
}