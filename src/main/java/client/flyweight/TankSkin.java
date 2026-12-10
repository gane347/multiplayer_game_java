package client.flyweight;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

public final class TankSkin implements TankSprite {
    private final String team;
    private final SkinImages images;

    TankSkin(String team) {   // package-private: only TankSpriteProxy creates skins
        this.team = team;
        this.images = SkinImages.load(team);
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
