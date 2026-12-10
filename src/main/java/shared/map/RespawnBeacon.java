package shared.map;

import java.awt.Color;

import shared.map.visitor.MapObjectVisitor;

public final class RespawnBeacon extends MapObject {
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

    @Override
    public void accept(MapObjectVisitor visitor) {
        visitor.visitRespawnBeacon(this);
    }
}
