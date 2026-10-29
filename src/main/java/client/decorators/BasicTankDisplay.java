package client.decorators;

import java.awt.Graphics2D;
import shared.tank.Tank;

/** Base display component; visual details are added by decorators. */
public final class BasicTankDisplay implements TankDisplayComponent {
    @Override public void draw(Graphics2D graphics, int x, int y, int size, String playerName, Tank tank) {
        // Deliberately empty: decorators add labels around the tank.
    }
}
