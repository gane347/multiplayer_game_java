package client.decorators;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import shared.map.Base;

/**
 * Decorator that adds a clear ownership visual to a base after it is captured.
 * It draws a team-coloured banner and border on top of the wrapped base display.
 */
public final class BaseOwnershipDecorator implements BaseDisplayComponent {
    private final BaseDisplayComponent wrapped;

    public BaseOwnershipDecorator(BaseDisplayComponent wrapped) {
        this.wrapped = wrapped;
    }

    @Override
    public void draw(Graphics2D g, Base base, String capturingTeam, double progress) {
        wrapped.draw(g, base, capturingTeam, progress);

        String owner = base.getTeam();
        if (!"red".equals(owner) && !"blue".equals(owner)) {
            // Neutral bases keep the basic neutral appearance.
            return;
        }

        Color teamColor = "red".equals(owner)
                ? new Color(235, 75, 75)
                : new Color(55, 125, 235);
        int x = base.getX();
        int y = base.getY();
        int w = base.getWidth();
        int h = base.getHeight();

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            // Strong outer border communicates the current owner.
            g2.setColor(teamColor);
            g2.setStroke(new BasicStroke(3.0f));
            g2.drawRect(x - 2, y - 2, w + 4, h + 4);

            // A small, translucent ownership banner remains visible over the base.
            int bannerHeight = Math.min(13, Math.max(9, h / 3));
            g2.setColor(new Color(teamColor.getRed(), teamColor.getGreen(), teamColor.getBlue(), 225));
            g2.fillRect(x + 1, y + 1, Math.max(0, w - 2), bannerHeight);

            g2.setFont(g2.getFont().deriveFont(Font.BOLD, 9.0f));
            g2.setColor(Color.WHITE);
            String label = "RED".equalsIgnoreCase(owner) ? "RED" : "BLUE";
            FontMetrics fm = g2.getFontMetrics();
            int textX = x + (w - fm.stringWidth(label)) / 2;
            int textY = y + (bannerHeight - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(label, textX, textY);
        } finally {
            g2.dispose();
        }
    }
}
