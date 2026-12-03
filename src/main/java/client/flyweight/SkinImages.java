package client.flyweight;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

import javax.imageio.ImageIO;

final class SkinImages {
    static final double HULL_SCALE = 1.2;

    final BufferedImage hull;
    final BufferedImage cannon;
    final double cannonPivotX;
    final double cannonPivotY;

    private SkinImages(BufferedImage hull, BufferedImage cannon) {
        this.hull = hull;
        this.cannon = cannon;
        this.cannonPivotX = cannon.getWidth() / 2.0;
        this.cannonPivotY = findTurretCentre(cannon);
    }

    static SkinImages load(String team) {
        String colour = "blue".equals(team) ? "blue" : "red";
        return new SkinImages(read("/tanks/" + colour + "_hull.png"), read("/tanks/" + colour + "_cannon.png"));
    }

    private static BufferedImage read(String path) {
        try (InputStream in = SkinImages.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Missing image " + path
                        + " - put the tank images in src/main/resources/tanks/");
            }
            return ImageIO.read(in);
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not read " + path, exception);
        }
    }

    private static double findTurretCentre(BufferedImage image) {
        int top = -1;
        int bottom = -1;
        for (int y = 0; y < image.getHeight(); y++) {
            int width = opaqueWidth(image, y);
            if (width > 0) {
                bottom = y;
            }
            if (top < 0 && width > image.getWidth() / 2) {
                top = y;
            }
        }
        return top < 0 ? image.getHeight() / 2.0 : (top + bottom) / 2.0;
    }

    private static int opaqueWidth(BufferedImage image, int y) {
        int left = -1;
        int right = -1;
        for (int x = 0; x < image.getWidth(); x++) {
            if ((image.getRGB(x, y) >>> 24) > 20) {
                if (left < 0) {
                    left = x;
                }
                right = x;
            }
        }
        return left < 0 ? 0 : right - left + 1;
    }

    void paint(Graphics2D g, double x, double y, int size, double hullAngle, double turretAngle) {
        double centreX = x + size / 2.0;
        double centreY = y + size / 2.0;
        double scale = size * HULL_SCALE / hull.getHeight();
        AffineTransform original = g.getTransform();

        g.translate(centreX, centreY);
        g.rotate(hullAngle + Math.PI / 2);
        g.scale(scale, scale);
        g.translate(-hull.getWidth() / 2.0, -hull.getHeight() / 2.0);
        g.drawImage(hull, 0, 0, null);
        g.setTransform(original);

        g.translate(centreX, centreY);
        g.rotate(turretAngle + Math.PI / 2);
        g.scale(scale, scale);
        g.translate(-cannonPivotX, -cannonPivotY);
        g.drawImage(cannon, 0, 0, null);
        g.setTransform(original);
    }

    long pixelBytes() {
        return bytes(hull) + bytes(cannon);
    }

    static long bytes(BufferedImage image) {
        var buffer = image.getRaster().getDataBuffer();
        return (long) buffer.getSize() * buffer.getNumBanks() * java.awt.image.DataBuffer.getDataTypeSize(buffer.getDataType()) / 8;
    }
}
