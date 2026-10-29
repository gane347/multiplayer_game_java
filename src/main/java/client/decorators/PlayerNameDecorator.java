package client.decorators;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import shared.tank.Tank;

/** Adds the player's name above the tank. */
public final class PlayerNameDecorator extends TankDisplayDecorator {
    public PlayerNameDecorator(TankDisplayComponent wrapped) { super(wrapped); }
    @Override public void draw(Graphics2D g, int x, int y, int size, String playerName, Tank tank) {
        super.draw(g, x, y, size, playerName, tank);
        Font old = g.getFont();
        g.setFont(old.deriveFont(Font.BOLD, 12f));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Color.BLACK);
        g.drawString(playerName, x + (size - fm.stringWidth(playerName)) / 2, y - 22);
        g.setFont(old);
    }
}
