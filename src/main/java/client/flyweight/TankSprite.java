package client.flyweight;

import java.awt.Graphics2D;

public interface TankSprite {

    /**
     * @param x           left edge of the tank's square on the map
     * @param y           top edge of the tank's square on the map
     * @param size        side of the tank's square (light 20, medium 24, heavy 30)
     * @param hullAngle   direction the hull drives, radians (0 = right, PI/2 = down)
     * @param turretAngle direction the cannon aims, radians
     */
    void draw(Graphics2D graphics, double x, double y, int size, double hullAngle, double turretAngle);

    String getTeam();
}
