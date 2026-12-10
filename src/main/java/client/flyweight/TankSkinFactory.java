package client.flyweight;

import java.util.HashMap;
import java.util.Map;

public final class TankSkinFactory {
    private final Map<String, TankSprite> skins = new HashMap<>();

    public synchronized TankSprite getSkin(String team) {
        String key = "neutral".equals(team) ? "neutral" : "blue".equals(team) ? "blue" : "red";
        TankSprite skin = skins.get(key);
        if (skin == null) {
            skin = new TankSpriteProxy(key);
            skins.put(key, skin);
        }
        return skin;
    }

    /** How many skins are in the pool (at most 3: red, blue and neutral). */
    public synchronized int getSkinCount() {
        return skins.size();
    }
}
