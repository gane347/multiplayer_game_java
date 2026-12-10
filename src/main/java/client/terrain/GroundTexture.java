package client.terrain;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;

public final class GroundTexture {
    private final Color fallback;
    private final BufferedImage tile;

    public GroundTexture(String mapName) {
        String name = switch (mapName) {
            case "icefield", "ruins" -> mapName;
            default -> "classic";
        };
        fallback = switch (name) {
            case "icefield" -> new Color(119, 130, 136);
            case "ruins" -> new Color(128, 148, 77);
            default -> new Color(198, 165, 109);
        };
        BufferedImage selected = null;
        try (InputStream stream = GroundTexture.class.getResourceAsStream("/terrain/" + name + ".png")) {
            if (stream != null) {
                BufferedImage image = ImageIO.read(stream);
                if (image != null) {
                    // Decode and convert once, eliminating per-frame alpha conversion.
                    selected = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = selected.createGraphics();
                    g.setColor(fallback);
                    g.fillRect(0, 0, selected.getWidth(), selected.getHeight());
                    g.drawImage(image, 0, 0, null);
                    g.dispose();
                }
            }
        } catch (IOException ex) {
            System.err.println("Could not load ground texture: " + name + ": " + ex.getMessage());
        }
        tile = selected;
    }

    /** Must be called after translating to world coordinates, before all other drawing. */
    public void draw(Graphics2D graphics, int width, int height) {
        Rectangle visible = graphics.getClipBounds();
        Rectangle world = new Rectangle(0, 0, width, height);
        Rectangle area = visible == null ? world : world.intersection(visible);
        if (area.isEmpty()) return;
        if (tile == null) {
            Paint previous = graphics.getPaint();
            graphics.setColor(fallback);
            graphics.fill(area);
            graphics.setPaint(previous);
            return;
        }

        int tw = tile.getWidth(), th = tile.getHeight();
        for (int y = area.y / th * th; y < area.y + area.height; y += th) {
            for (int x = area.x / tw * tw; x < area.x + area.width; x += tw) {
                int left = Math.max(x, area.x), top = Math.max(y, area.y);
                int right = Math.min(x + tw, area.x + area.width);
                int bottom = Math.min(y + th, area.y + area.height);
                graphics.drawImage(tile, left, top, right, bottom,
                        left - x, top - y, right - x, bottom - y, null);
            }
        }
    }
}
