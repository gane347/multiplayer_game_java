package client.decorators;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import shared.tank.Tank;

/** Adds the selected tank type and engine below the player name. */
public final class SelectedTankDecorator extends TankDisplayDecorator {
    public SelectedTankDecorator(TankDisplayComponent wrapped) { super(wrapped); }
    @Override public void draw(Graphics2D g, int x, int y, int size, String playerName, Tank tank) {
        super.draw(g, x, y, size, playerName, tank);
        String text = (tank.getType() + " / " + tank.getEngine().getType()).toUpperCase();
        Font old = g.getFont();
        g.setFont(old.deriveFont(Font.PLAIN, 10f));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Color.BLACK);
        g.drawString(text, x + (size - fm.stringWidth(text)) / 2, y - 8);
        g.setFont(old);
    }
}
