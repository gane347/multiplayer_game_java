package client.flyweight;

import java.util.HashMap;
import java.util.Map;

public final class TankSkinFactory {
    private final Map<String, TankSkin> skins = new HashMap<>();

    public synchronized TankSprite getSkin(String team) {
        String key = "blue".equals(team) ? "blue" : "red";
        TankSkin skin = skins.get(key);
        if (skin == null) {
            skin = new TankSkin(key);
            skins.put(key, skin);
        }
        return skin;
    }

    /** How many skins are in the pool (at most 2: red and blue). */
    public synchronized int getSkinCount() {
        return skins.size();
    }
}
