package client.decorators;

import java.awt.Graphics2D;
import shared.tank.Tank;

public abstract class TankDisplayDecorator implements TankDisplayComponent {
    protected final TankDisplayComponent wrapped;
    protected TankDisplayDecorator(TankDisplayComponent wrapped) { this.wrapped = wrapped; }
    @Override public void draw(Graphics2D graphics, int x, int y, int size, String playerName, Tank tank) {
        wrapped.draw(graphics, x, y, size, playerName, tank);
    }
}
