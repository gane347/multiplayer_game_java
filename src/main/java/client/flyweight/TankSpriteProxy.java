package client.flyweight;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;

public final class TankSpriteProxy implements TankSprite {
    private final String team;
    private TankSkin realSkin;
    private boolean loadFailed;

    TankSpriteProxy(String team) {
        this.team = team;
    }

    @Override
    public void draw(Graphics2D graphics, double x, double y, int size, double hullAngle, double turretAngle) {
        TankSkin skin = getRealSkin();
        if (skin == null) {
            drawPlaceholder(graphics, x, y, size, turretAngle);
            return;
        }
        skin.draw(graphics, x, y, size, hullAngle, turretAngle);
    }

    @Override
    public String getTeam() {
        return team;
    }

    synchronized TankSkin getRealSkin() {
        if (realSkin == null && !loadFailed) {
            try {
                realSkin = new TankSkin(team);
            } catch (RuntimeException exception) {
                loadFailed = true;
                System.err.println("[client] could not load the " + team + " tank skin, drawing a placeholder: "
                        + exception.getMessage());
            }
        }
        return realSkin;
    }

    private void drawPlaceholder(Graphics2D graphics, double x, double y, int size, double turretAngle) {
        Color oldColor = graphics.getColor();
        Stroke oldStroke = graphics.getStroke();
        graphics.setColor(placeholderColor());
        graphics.fill(new Rectangle2D.Double(x, y, size, size));
        double centreX = x + size / 2.0;
        double centreY = y + size / 2.0;
        graphics.setColor(Color.BLACK);
        graphics.setStroke(new BasicStroke(3f));
        graphics.draw(new Line2D.Double(centreX, centreY,
                centreX + Math.cos(turretAngle) * size * 0.8, centreY + Math.sin(turretAngle) * size * 0.8));
        graphics.setStroke(oldStroke);
        graphics.setColor(oldColor);
    }

    private Color placeholderColor() {
        return switch (team) {
            case "blue" -> new Color(55, 125, 235);
            case "neutral" -> new Color(150, 150, 150);
            default -> new Color(235, 75, 75);
        };
    }
}
