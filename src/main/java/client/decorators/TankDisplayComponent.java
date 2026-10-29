package client.decorators;

import java.awt.Graphics2D;
import shared.tank.Tank;

/** Component in the Decorator pattern for tank-related display elements. */
public interface TankDisplayComponent {
    void draw(Graphics2D graphics, int x, int y, int size, String playerName, Tank tank);
}
