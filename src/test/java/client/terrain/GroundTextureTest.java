package client.terrain;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

/** Headless rendering check for resource loading, camera anchoring and layer order. */
public final class GroundTextureTest {
    private static void check(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }
    public static void main(String[] args) throws Exception {
        for (String name : new String[]{"classic", "icefield", "ruins"}) {
            var tile = ImageIO.read(GroundTextureTest.class.getResource("/terrain/" + name + ".png"));
            check(tile.getWidth() == 512 && tile.getHeight() == 512, name + " tile dimensions");
            var texture = new GroundTexture(name);
            var view = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = view.createGraphics();
            g.setClip(0,0,800,600);
            g.translate(-600,-700);
            g.setColor(Color.RED);
            texture.draw(g,2400,1800);
            check(view.getRGB(10,10) == tile.getRGB(610%512,710%512), name + " world anchored");
            check(view.getRGB(10,10) != view.getRGB(20,20), name + " actual texture");
            check(Color.RED.equals(g.getPaint()), name + " paint restored");
            g.fillRect(620,720,20,20);
            check(view.getRGB(25,25) == Color.RED.getRGB(), name + " foreground drawn on top");
            g.dispose();
        }
        System.out.println("Ground texture rendering checks passed.");
    }
}
