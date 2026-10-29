package client.decorators;

import java.awt.Graphics2D;

public interface ScoreboardComponent {
    void draw(Graphics2D graphics, int redScore, int blueScore);
}
