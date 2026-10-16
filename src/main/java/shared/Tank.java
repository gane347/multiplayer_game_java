package shared;

import java.awt.Color;

public abstract class Tank {
    private String hull;
    private int maxHealth;
    private int size;
    private String tracks;
    private int movementSpeed;
    private String cannon;

    protected Tank() {
    }

    public int getMaxHealth() { return maxHealth; }
    public int getMovementSpeed() { return movementSpeed; }
    public int getSize() { return size; }
    public String getHull() { return hull; }
    public String getTracks() { return tracks; }
    public String getCannon() { return cannon; }
    public abstract String getType();

    void setBody(String hull, int maxHealth, int size) {
        this.hull = hull;
        this.maxHealth = maxHealth;
        this.size = size;
    }

    void setTracks(String tracks, int movementSpeed) {
        this.tracks = tracks;
        this.movementSpeed = movementSpeed;
    }

    void setCannon(String cannon) {
        this.cannon = cannon;
    }

    boolean isComplete() {
        return hull != null && tracks != null && cannon != null;
    }

    public Color getColor(String team) {
        boolean blue = "blue".equals(team);
        return switch (getType()) {
            case "light" -> blue ? new Color(130, 180, 255) : new Color(255, 130, 130);
            case "heavy" -> blue ? new Color(20, 70, 160) : new Color(160, 25, 25);
            default -> blue ? new Color(55, 125, 235) : new Color(235, 75, 75);
        };
    }
}