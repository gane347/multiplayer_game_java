package shared.map;

import java.awt.Color;

public final class RespawnBeacon extends MapObjects {
    private final String team;

    public RespawnBeacon(int x, int y, int size, String team) {
        this(x, y, size, size, team);
    }

    public RespawnBeacon(int x, int y, int width, int height, String team) {
        super(x, y, width, height);
        this.team = team;
    }

    public String getTeam() { return team; }

    @Override
    public Color getColor() {
        return "blue".equals(team) ? new Color(20, 70, 160) : new Color(160, 25, 25);
    }
}
