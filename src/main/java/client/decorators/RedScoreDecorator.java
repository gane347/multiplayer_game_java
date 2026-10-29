package client.decorators;

import java.awt.Color;
import java.awt.Graphics2D;

public final class RedScoreDecorator extends ScoreboardDecorator {
    public RedScoreDecorator(ScoreboardComponent wrapped) { super(wrapped); }
    @Override public void draw(Graphics2D g, int redScore, int blueScore) {
        super.draw(g, redScore, blueScore);
        g.setColor(new Color(190, 35, 35));
        g.drawString("RED: " + redScore, 585, 49);
    }
}
