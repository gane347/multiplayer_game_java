package client.flyweight;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

public final class UnsharedTankSkin implements TankSprite {
    private final String team;
    private final SkinImages images;

    public UnsharedTankSkin(String team) {
        this.team = team;
        this.images = SkinImages.load(team);   // a fresh load for every single tank
    }

    @Override
    public void draw(Graphics2D graphics, double x, double y, int size, double hullAngle, double turretAngle) {
        images.paint(graphics, x, y, size, hullAngle, turretAngle);
    }

    @Override
    public String getTeam() {
        return team;
    }

    BufferedImage hullImage() {
        return images.hull;
    }

    BufferedImage cannonImage() {
        return images.cannon;
    }
}
