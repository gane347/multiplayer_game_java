package client.render;

import java.awt.Color;
import java.awt.Graphics2D;

import client.Session;
import client.decorators.BaseDisplayComponent;
import shared.artifact.Artifact;
import shared.map.Base;
import shared.map.GroundObject;
import shared.map.MapObject;
import shared.map.RespawnBeacon;
import shared.map.Wall;
import shared.map.visitor.MapObjectVisitor;

public final class MapRenderVisitor implements MapObjectVisitor {
    private final Graphics2D graphics;
    private final Session session;
    private final BaseDisplayComponent baseDisplay;
    private int baseNumber;

    public MapRenderVisitor(Graphics2D graphics, Session session, BaseDisplayComponent baseDisplay) {
        this.graphics = graphics;
        this.session = session;
        this.baseDisplay = baseDisplay;
    }

    @Override
    public void visitWall(Wall wall) {
        fill(wall);
    }

    @Override
    public void visitGroundObject(GroundObject ground) {
        fill(ground);
    }

    @Override
    public void visitRespawnBeacon(RespawnBeacon beacon) {
        fill(beacon);
        graphics.setColor(Color.WHITE);
        graphics.drawRect(beacon.getX(), beacon.getY(), beacon.getWidth(), beacon.getHeight());
        graphics.drawString("B", beacon.getX() + beacon.getWidth() / 2 - 4,
                beacon.getY() + beacon.getHeight() / 2 + 5);
    }

    @Override
    public void visitBase(Base base) {
        Session.BaseCaptureState state = session.getBaseCaptureState(base.getX(), base.getY());
        baseDisplay.draw(graphics, base, state == null ? null : state.team(),
                state == null ? 0.0 : state.progress());
        String label = "B" + (++baseNumber);
        graphics.setColor(Color.BLACK);
        graphics.fillRoundRect(base.getX() + base.getWidth() / 2 - 14, base.getY() - 19, 28, 17, 5, 5);
        graphics.setColor(Color.WHITE);
        graphics.drawString(label, base.getX() + base.getWidth() / 2 - 8, base.getY() - 6);
    }

    @Override
    public void visitArtifact(Artifact artifact) {
        int x = artifact.getX();
        int y = artifact.getY();
        graphics.setColor(artifact.getColor());
        graphics.fillRoundRect(x, y, artifact.getWidth(), artifact.getHeight(), 6, 6);
        graphics.setColor(Color.WHITE);
        graphics.drawString(artifact.getType().substring(0, 1).toUpperCase(), x + 6, y + 15);
    }

    private void fill(MapObject object) {
        graphics.setColor(object.getColor());
        graphics.fillRect(object.getX(), object.getY(), object.getWidth(), object.getHeight());
    }
}
