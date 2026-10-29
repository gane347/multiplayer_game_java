package client.decorators;

import java.awt.Graphics2D;
import shared.map.Base;

public interface BaseDisplayComponent {
    void draw(Graphics2D graphics, Base base, String capturingTeam, double progress);
}
