package client.decorators;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Font;

/** Base scoreboard display; score labels are contributed by decorators. */
public final class BasicScoreboardDisplay implements ScoreboardComponent {
    @Override public void draw(Graphics2D g, int redScore, int blueScore) {
        g.setColor(new Color(255, 255, 255, 220));
        g.fillRoundRect(570, 10, 215, 52, 12, 12);
        g.setColor(Color.DARK_GRAY);
        g.drawRoundRect(570, 10, 215, 52, 12, 12);
        g.setFont(g.getFont().deriveFont(Font.BOLD, 13f));
        g.drawString("BASE CONTROL SCORE", 585, 28);
    }
}
