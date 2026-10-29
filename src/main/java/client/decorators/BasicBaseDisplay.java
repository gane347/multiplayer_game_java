package client.decorators;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import shared.map.Base;

/** Draws the base itself; decorators add capture-state visuals. */
public final class BasicBaseDisplay implements BaseDisplayComponent {
    @Override public void draw(Graphics2D g, Base base, String capturingTeam, double progress) {
        int x = base.getX(), y = base.getY(), w = base.getWidth(), h = base.getHeight();
        g.setColor(base.getColor());
        g.fillRect(x, y, w, h);
        g.setColor(Color.WHITE);
        g.drawRect(x, y, w, h);
        String name = base.getTeam() == null ? "-" : base.getTeam();
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(name, x + (w - metrics.stringWidth(name)) / 2, y + (h + metrics.getAscent()) / 2 - 2);
    }
}
