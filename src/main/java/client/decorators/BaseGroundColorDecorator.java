package client.decorators;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import shared.map.Base;

/**
 * Decorator that recolours the actual ground/fill of a captured base to its
 * owner's team colour. It intentionally paints over the wrapped base fill so
 * ownership is visible on the ground, not only as a banner or border.
 */
public final class BaseGroundColorDecorator implements BaseDisplayComponent {
    private final BaseDisplayComponent wrapped;

    public BaseGroundColorDecorator(BaseDisplayComponent wrapped) {
        this.wrapped = wrapped;
    }

    @Override
    public void draw(Graphics2D g, Base base, String capturingTeam, double progress) {
        wrapped.draw(g, base, capturingTeam, progress);

        String owner = base.getTeam();
        if (!"red".equalsIgnoreCase(owner) && !"blue".equalsIgnoreCase(owner)) {
            return; // Keep neutral bases in their original neutral colour.
        }

        Color teamColor = "red".equalsIgnoreCase(owner)
                ? new Color(205, 48, 48)
                : new Color(40, 95, 205);
        int x = base.getX();
        int y = base.getY();
        int w = base.getWidth();
        int h = base.getHeight();

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            // Opaque fill deliberately changes the base's ground colour.
            g2.setColor(teamColor);
            g2.fillRect(x + 1, y + 1, Math.max(0, w - 2), Math.max(0, h - 2));

            // Add a subtle translucent highlight so the coloured ground is
            // visible while the base still reads as a distinct map object.
            g2.setColor(new Color(255, 255, 255, 35));
            g2.fillRect(x + 3, y + 3, Math.max(0, w - 6), Math.max(0, h / 4));

            g2.setStroke(new BasicStroke(1.5f));
            g2.setColor(new Color(255, 255, 255, 220));
            g2.drawRect(x, y, w, h);

            g2.setFont(g2.getFont().deriveFont(Font.BOLD, 9.0f));
            g2.setColor(Color.WHITE);
            String label = "red".equalsIgnoreCase(owner) ? "RED" : "BLUE";
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(label, x + (w - fm.stringWidth(label)) / 2,
                    y + (h + fm.getAscent()) / 2 - 2);
        } finally {
            g2.dispose();
        }
    }
}
