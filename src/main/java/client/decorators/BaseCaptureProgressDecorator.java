package client.decorators;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import shared.map.Base;

/** Decorator that draws a team-coloured four-second capture progress bar. */
public final class BaseCaptureProgressDecorator implements BaseDisplayComponent {
    private final BaseDisplayComponent wrapped;
    public BaseCaptureProgressDecorator(BaseDisplayComponent wrapped) { this.wrapped = wrapped; }

    @Override public void draw(Graphics2D g, Base base, String team, double progress) {
        wrapped.draw(g, base, team, progress);
        if (team == null || progress <= 0) return;
        int x = base.getX(), y = base.getY(), w = base.getWidth();
        Color teamColor = "red".equals(team) ? new Color(235, 75, 75) : new Color(55, 125, 235);
        int barY = y - 9;
        g.setColor(new Color(35, 35, 35, 210));
        g.fillRoundRect(x, barY, w, 6, 6, 6);
        g.setColor(teamColor);
        g.fillRoundRect(x, barY, (int)Math.round(w * Math.max(0, Math.min(1, progress))), 6, 6, 6);
        g.setStroke(new BasicStroke(1.5f));
        g.setColor(teamColor);
        g.drawRect(x - 3, y - 3, w + 6, base.getHeight() + 6);
        g.setStroke(new BasicStroke(1f));
    }
}
