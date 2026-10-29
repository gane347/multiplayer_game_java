package client.decorators;

import java.awt.Color;
import java.awt.Graphics2D;

public final class BlueScoreDecorator extends ScoreboardDecorator {
    public BlueScoreDecorator(ScoreboardComponent wrapped) { super(wrapped); }
    @Override public void draw(Graphics2D g, int redScore, int blueScore) {
        super.draw(g, redScore, blueScore);
        g.setColor(new Color(25, 75, 185));
        g.drawString("BLUE: " + blueScore, 680, 49);
    }
}
