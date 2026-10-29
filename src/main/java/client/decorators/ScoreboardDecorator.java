package client.decorators;

import java.awt.Graphics2D;

public abstract class ScoreboardDecorator implements ScoreboardComponent {
    protected final ScoreboardComponent wrapped;
    protected ScoreboardDecorator(ScoreboardComponent wrapped) { this.wrapped = wrapped; }
    @Override public void draw(Graphics2D g, int redScore, int blueScore) { wrapped.draw(g, redScore, blueScore); }
}
