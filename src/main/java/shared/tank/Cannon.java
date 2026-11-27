package shared.tank;

/**
 * A tank's main gun. The builders fit one in addWeapons().
 *
 * The server uses these numbers to decide reload time, pellet flight and damage;
 * the client uses them to show stats and to avoid sending shots that are still reloading.
 * A cannon never changes after it is made, so prototype copies can share it.
 */
public final class Cannon {
    private final String name;
    private final int damage;
    private final int reloadMillis;
    private final int range;
    private final int bulletSpeed;
    private final int bulletRadius;
    private final int explosionRadius;
    private final int explosionDamage;

    /**
     * @param damage          damage of a direct hit
     * @param reloadMillis    time between shots
     * @param range           how far the pellet flies, in pixels
     * @param bulletSpeed     pellet speed, in pixels per second
     * @param bulletRadius    pellet size, in pixels
     * @param explosionRadius 0 for no explosion
     * @param explosionDamage damage to every enemy inside the explosion
     */
    public Cannon(String name, int damage, int reloadMillis, int range, int bulletSpeed,
                  int bulletRadius, int explosionRadius, int explosionDamage) {
        this.name = name;
        this.damage = damage;
        this.reloadMillis = reloadMillis;
        this.range = range;
        this.bulletSpeed = bulletSpeed;
        this.bulletRadius = bulletRadius;
        this.explosionRadius = explosionRadius;
        this.explosionDamage = explosionDamage;
    }

    public String getName() { return name; }
    public int getDamage() { return damage; }
    public int getReloadMillis() { return reloadMillis; }
    public int getRange() { return range; }
    public int getBulletSpeed() { return bulletSpeed; }
    public int getBulletRadius() { return bulletRadius; }
    public int getExplosionRadius() { return explosionRadius; }
    public int getExplosionDamage() { return explosionDamage; }

    public boolean isExplosive() {
        return explosionRadius > 0;
    }

    @Override
    public String toString() {
        return name;
    }
}
