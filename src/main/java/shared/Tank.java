package shared;

import java.awt.Color;

public abstract class Tank {
    private final int maxHealth;
    private final int movementSpeed;
    private final int size;

    protected Tank(int maxHealth, int movementSpeed, int size) {
        this.maxHealth = maxHealth;
        this.movementSpeed = movementSpeed;
        this.size = size;
    }

    public int getMaxHealth() { return maxHealth; }
    public int getMovementSpeed() { return movementSpeed; }
    public int getSize() { return size; }
    public abstract String getType();

    public Color getColor(String team) {
        boolean blue = "blue".equals(team);
        return switch (getType()) {
            case "light" -> blue ? new Color(130, 180, 255) : new Color(255, 130, 130);
            case "heavy" -> blue ? new Color(20, 70, 160) : new Color(160, 25, 25);
            default -> blue ? new Color(55, 125, 235) : new Color(235, 75, 75);
        };
    }
}
