package shared.map;

import java.awt.Color;

import shared.map.visitor.MapObjectVisitor;

public final class Base extends MapObject {
    private volatile String team;
    private volatile long ownershipRevision;

    public Base(int x, int y, int size, String team) {
        this(x, y, size, size, team);
    }

    public Base(int x, int y, int width, int height, String team) {
        super(x, y, width, height);
        this.team = team;
    }

    public String getTeam() {
        return team;
    }

    public long getOwnershipRevision() { return ownershipRevision; }

    public synchronized void setTeam(String team) {
        if (!java.util.Objects.equals(this.team, team)) ownershipRevision++;
        this.team = team;
    }

    @Override
    public Color getColor() {
        if ("blue".equals(team)) return new Color(55, 125, 235);
        if ("red".equals(team)) return new Color(235, 75, 75);
        return new Color(165, 165, 170);
    }

    @Override
    public void accept(MapObjectVisitor visitor) {
        visitor.visitBase(this);
    }
}
