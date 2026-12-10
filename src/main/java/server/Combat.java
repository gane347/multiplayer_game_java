package server;

import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import server.pickup.AmmoBoxSlot;
import server.pickup.ArtifactSlot;
import server.pickup.CamouflageSlot;
import server.pickup.MedicBagSlot;
import server.pickup.PassThroughSlot;
import shared.artifact.Artifact;
import shared.map.Base;
import shared.map.MapObject;
import shared.map.Wall;
import shared.tank.Cannon;
import shared.tank.DefaultTankFactory;
import shared.tank.Tank;
import shared.tank.TankFactory;
import shared.tank.state.StateManager;
import shared.tank.state.TankActions;

/**
 * Server-side combat. The server is the only one that decides hits:
 * clients only say "I fire at this angle"; the server checks the reload time,
 * flies the pellet, finds what it hits, applies damage, and tells everyone.
 *
 * It also handles health, death, the 5-second respawn at a base, and
 * eliminating a player whose team owns no bases.
 */
final class Combat {
    private static final long TICK_MILLIS = 16;
    private static final long RELOAD_TOLERANCE_MILLIS = 40;   // allows for network jitter
    private static final double SUBSTEP = 4.0;                 // pellets move in 4 px steps so they can't skip through a tank
    private static final int MAP_WIDTH = 800;
    private static final int MAP_HEIGHT = 600;

    private static final Pattern ID_PATTERN = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern X_PATTERN = Pattern.compile("\"x\"\\s*:\\s*(-?\\d+)");
    private static final Pattern Y_PATTERN = Pattern.compile("\"y\"\\s*:\\s*(-?\\d+)");
    private static final Pattern TEAM_PATTERN = Pattern.compile("\"team\"\\s*:\\s*\"(red|blue)\"");
    private static final Pattern TANK_PATTERN = Pattern.compile("\"tank\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern READY_PATTERN = Pattern.compile("\"ready\"\\s*:\\s*(true|false)");
    private static final Pattern ANGLE_PATTERN = Pattern.compile("\"angle\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)");

    private final class Fighter implements TankActions {
        final String id;
        String team;
        String tankType;
        int x;
        int y;
        boolean ready;
        int health;
        int maxHealth;
        int medkits;
        long lastShotMillis;
        final StateManager states = new StateManager(this);

        Fighter(String id) {
            this.id = id;
        }

        boolean canBeHit() {
            return states.getState().canBeHit() && ready && team != null;
        }

        @Override
        public void tankStateChanged(StateManager manager) {
            System.out.println("[server] " + id + " is now " + manager.getState().getName());
            broadcast.accept(stateMessage(this));
        }

        @Override
        public void weaponStateChanged(StateManager manager) {
            broadcast.accept(weaponMessage(this));
        }

        @Override
        public boolean isFullHealth() {
            return health >= maxHealth;
        }

        @Override
        public void heal(int percentOfMax) {
            health = Math.min(maxHealth, health + Math.max(1, maxHealth * percentOfMax / 100));
            broadcastHealth(this);
        }

        @Override
        public void addMedkit() {
            medkits++;
            broadcast.accept(inventoryMessage(this));
        }

        @Override
        public boolean takeMedkit() {
            if (medkits == 0) {
                return false;
            }
            medkits--;
            broadcast.accept(inventoryMessage(this));
            return true;
        }

        @Override
        public boolean hasBaseToRespawnAt() {
            return chooseRespawnBase(team) != null;
        }

        @Override
        public void respawnAtBase() {
            respawn(this);
        }
    }

    /** A pellet in flight. */
    private static final class Bullet {
        final String id;
        final String shooter;
        final String team;
        final Cannon cannon;
        final double dx;
        final double dy;
        double x;
        double y;
        double travelled;

        Bullet(String id, String shooter, String team, Cannon cannon, double x, double y, double angle) {
            this.id = id;
            this.shooter = shooter;
            this.team = team;
            this.cannon = cannon;
            this.x = x;
            this.y = y;
            this.dx = Math.cos(angle);
            this.dy = Math.sin(angle);
        }
    }

    private final shared.map.AbstractMap map;
    private final Consumer<String> broadcast;
    private final ArtifactSlot artifactSlots = new CamouflageSlot();
    private final TankFactory tankFactory = new DefaultTankFactory();
    private final java.util.Map<String, Tank> tankStats = new HashMap<>();
    private final java.util.Map<String, Base> homeBases = new HashMap<>();
    private final List<Rectangle> walls = new ArrayList<>();
    private final java.util.Map<String, Fighter> fighters = new LinkedHashMap<>();
    private final List<Bullet> bullets = new ArrayList<>();
    private final Random random = new Random();
    private final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "combat-ticker");
        thread.setDaemon(true);
        return thread;
    });
    private int nextBulletNumber = 1;
    private long lastTickNanos;

    /**
     * @param map       the server's map; its bases' owners are updated by base capture
     * @param broadcast sends a message to every connected player
     */
    Combat(shared.map.AbstractMap map, Consumer<String> broadcast) {
        artifactSlots.setNextChain(new MedicBagSlot())
                .setNextChain(new AmmoBoxSlot())
                .setNextChain(new PassThroughSlot());
        this.map = map;
        this.broadcast = broadcast;
        for (MapObject object : map.getObjects()) {
            if (object instanceof Wall) {
                walls.add(bounds(object));
            } else if (object instanceof Base base && base.getTeam() != null) {
                homeBases.put(base.getTeam(), base);   // each team's starting base
            }
        }
    }

    void start() {
        ticker.scheduleAtFixedRate(() -> {
            try {
                tick();
            } catch (RuntimeException exception) {
                // an uncaught exception would stop all future ticks
                System.err.println("[server] combat tick failed: " + exception);
            }
        }, TICK_MILLIS, TICK_MILLIS, TimeUnit.MILLISECONDS);
    }

    // ------------------------------------------------------------------ messages from players

    /** Keeps the server's copy of a player's tank, team and position up to date. */
    synchronized void onPosition(String message) {
        String id = find(ID_PATTERN, message);
        String team = find(TEAM_PATTERN, message);
        String tankType = find(TANK_PATTERN, message);
        if (id == null || team == null || tankType == null || !tankFactory.getTankTypes().contains(tankType)) {
            return;
        }
        Fighter fighter = fighters.get(id);
        if (fighter == null) {
            fighter = new Fighter(id);
            fighter.tankType = tankType;
            fighter.maxHealth = stats(tankType).getMaxHealth();
            fighter.health = fighter.maxHealth;
            fighters.put(id, fighter);
            broadcastHealth(fighter);
        }
        if (!fighter.states.getState().canMove()) {
            return;   // a destroyed or healing tank doesn't move
        }
        fighter.team = team;
        fighter.ready = "true".equals(find(READY_PATTERN, message));
        String x = find(X_PATTERN, message);
        String y = find(Y_PATTERN, message);
        if (x != null && y != null) {
            fighter.x = Integer.parseInt(x);
            fighter.y = Integer.parseInt(y);
        }
        if (!tankType.equals(fighter.tankType)) {
            // Switching tank keeps the same share of health, e.g. half health stays half health.
            int newMax = stats(tankType).getMaxHealth();
            fighter.health = Math.max(1, (int) Math.round(fighter.health * (double) newMax / fighter.maxHealth));
            fighter.maxHealth = newMax;
            fighter.tankType = tankType;
            broadcastHealth(fighter);
        }
    }

    /** A player asks to fire. The server decides whether the shot happens. */
    synchronized void onFire(String message) {
        Fighter fighter = fighters.get(find(ID_PATTERN, message));
        String angleText = find(ANGLE_PATTERN, message);
        if (fighter == null || angleText == null || !fighter.canBeHit() || !fighter.states.getState().canFire()) {
            return;
        }
        Tank tank = stats(fighter.tankType);
        Cannon cannon = tank.getCannon();
        long now = System.currentTimeMillis();
        long reloadMillis = Math.round(cannon.getReloadMillis() * fighter.states.getWeaponState().reloadMultiplier());
        if (now - fighter.lastShotMillis < reloadMillis - RELOAD_TOLERANCE_MILLIS) {
            return;   // still reloading
        }
        fighter.lastShotMillis = now;

        double angle = Double.parseDouble(angleText);
        double half = tank.getSize() / 2.0;
        double muzzle = half + cannon.getBulletRadius() + 1;   // start just outside the tank
        double startX = fighter.x + half + Math.cos(angle) * muzzle;
        double startY = fighter.y + half + Math.sin(angle) * muzzle;
        Bullet bullet = new Bullet("b" + nextBulletNumber++, fighter.id, fighter.team, cannon, startX, startY, angle);
        bullets.add(bullet);
        broadcast.accept(String.format(Locale.ROOT,
                "{\"type\":\"bulletSpawn\",\"bulletId\":\"%s\",\"shooter\":\"%s\",\"team\":\"%s\","
                        + "\"px\":%.1f,\"py\":%.1f,\"angle\":%.4f,\"speed\":%d,\"range\":%d,\"radius\":%d}",
                bullet.id, fighter.id, fighter.team, startX, startY, angle,
                cannon.getBulletSpeed(), cannon.getRange(), cannon.getBulletRadius()));
        fighter.states.fired();   // e.g. firing gives camouflage away
    }

    synchronized void onUseMedkit(String message) {
        Fighter fighter = fighters.get(find(ID_PATTERN, message));
        if (fighter != null && fighter.canBeHit()) {
            fighter.states.useMedkit();
        }
    }

    synchronized boolean canPickUp(String id) {
        Fighter fighter = fighters.get(id);
        return fighter != null && fighter.canBeHit() && fighter.states.getState().canPickUp();
    }

    synchronized void onArtifactPicked(String id, Artifact artifact) {
        Fighter fighter = fighters.get(id);
        if (fighter != null) {
            artifactSlots.handle(artifact, fighter.states);
        }
    }

    synchronized void removePlayer(String id) {
        if (id != null) {
            fighters.remove(id);
        }
    }

    /** Destroyed and camouflaged tanks can't capture bases. */
    synchronized boolean canCapture(String id) {
        Fighter fighter = fighters.get(id);
        return fighter == null || fighter.states.getState().canCapture();
    }

    /** Brings a player who just joined up to date with everyone's health. */
    synchronized void sendStateTo(Consumer<String> client) {
        for (Fighter fighter : fighters.values()) {
            client.accept(healthMessage(fighter));
            client.accept(stateMessage(fighter));
            client.accept(weaponMessage(fighter));
        }
    }

    // ------------------------------------------------------------------ simulation

    private synchronized void tick() {
        long now = System.nanoTime();
        double seconds = lastTickNanos == 0 ? TICK_MILLIS / 1000.0 : (now - lastTickNanos) / 1e9;
        lastTickNanos = now;
        seconds = Math.min(seconds, 0.1);

        Iterator<Bullet> iterator = bullets.iterator();
        while (iterator.hasNext()) {
            if (advance(iterator.next(), seconds)) {
                iterator.remove();
            }
        }

        // Timed states (healing, camouflage, dead, rapid fire) end by themselves.
        for (Fighter fighter : fighters.values()) {
            fighter.states.update();
        }
    }

    /** Moves a pellet. Returns true when it has hit something or reached its range. */
    private boolean advance(Bullet bullet, double seconds) {
        double remaining = bullet.cannon.getBulletSpeed() * seconds;
        while (remaining > 0) {
            double step = Math.min(Math.min(SUBSTEP, remaining), bullet.cannon.getRange() - bullet.travelled);
            remaining -= SUBSTEP;
            bullet.x += bullet.dx * step;
            bullet.y += bullet.dy * step;
            bullet.travelled += step;

            Fighter target = enemyAt(bullet);
            if (target != null) {
                damage(target, bullet.cannon.getDamage(), bullet.shooter);
                finish(bullet, target.id);
                return true;
            }
            if (hitsWall(bullet) || bullet.travelled >= bullet.cannon.getRange() - 0.001) {
                finish(bullet, null);
                return true;
            }
        }
        return false;
    }

    private Fighter enemyAt(Bullet bullet) {
        Rectangle2D pellet = pelletBounds(bullet);
        for (Fighter fighter : fighters.values()) {
            if (fighter.canBeHit() && !fighter.team.equals(bullet.team)
                    && tankBounds(fighter).intersects(pellet)) {
                return fighter;
            }
        }
        return null;
    }

    private boolean hitsWall(Bullet bullet) {
        Rectangle2D pellet = pelletBounds(bullet);
        if (bullet.x < 0 || bullet.y < 0 || bullet.x > MAP_WIDTH || bullet.y > MAP_HEIGHT) {
            return true;
        }
        for (Rectangle wall : walls) {
            if (wall.intersects(pellet)) {
                return true;
            }
        }
        return false;
    }

    /** Ends a pellet's flight; explosive shells explode wherever they stop. */
    private void finish(Bullet bullet, String hitPlayerId) {
        boolean explodes = bullet.cannon.isExplosive();
        if (explodes) {
            explode(bullet);
        }
        broadcast.accept(String.format(Locale.ROOT,
                "{\"type\":\"bulletEnd\",\"bulletId\":\"%s\",\"px\":%.1f,\"py\":%.1f,\"explode\":%b,\"blast\":%d,\"target\":\"%s\"}",
                bullet.id, bullet.x, bullet.y, explodes, bullet.cannon.getExplosionRadius(),
                hitPlayerId == null ? "" : hitPlayerId));
    }

    /** Damages every enemy tank that the blast circle touches. */
    private void explode(Bullet bullet) {
        double radius = bullet.cannon.getExplosionRadius();
        for (Fighter fighter : new ArrayList<>(fighters.values())) {
            if (!fighter.canBeHit() || fighter.team.equals(bullet.team)) {
                continue;
            }
            Rectangle tank = tankBounds(fighter);
            double nearestX = Math.max(tank.x, Math.min(bullet.x, tank.x + tank.width));
            double nearestY = Math.max(tank.y, Math.min(bullet.y, tank.y + tank.height));
            if (Math.hypot(bullet.x - nearestX, bullet.y - nearestY) <= radius) {
                damage(fighter, bullet.cannon.getExplosionDamage(), bullet.shooter);
            }
        }
    }

    // ------------------------------------------------------------------ health, death, respawn

    private void damage(Fighter fighter, int amount, String attackerId) {
        if (!fighter.states.getState().canBeHit()) {
            return;
        }
        fighter.health = Math.max(0, fighter.health - amount);
        broadcastHealth(fighter);
        if (fighter.health == 0) {
            die(fighter, attackerId);
        }
    }

    /** Dead -> respawn after 5 s, or Eliminated with no bases: DeadState decides on the next ticks. */
    private void die(Fighter fighter, String attackerId) {
        broadcast.accept(String.format("{\"type\":\"died\",\"target\":\"%s\",\"by\":\"%s\"}", fighter.id, attackerId));
        System.out.println("[server] " + attackerId + " destroyed " + fighter.id);
        fighter.states.destroyed();
    }

    /** Called by DeadState when the 5 s are over and the team still has a base. */
    private void respawn(Fighter fighter) {
        Base base = chooseRespawnBase(fighter.team);
        int size = stats(fighter.tankType).getSize();
        fighter.x = base.getX() + (base.getWidth() - size) / 2;
        fighter.y = base.getY() + (base.getHeight() - size) / 2;
        fighter.health = fighter.maxHealth;
        broadcast.accept(String.format("{\"type\":\"respawn\",\"target\":\"%s\",\"px\":%d,\"py\":%d,\"hp\":%d,\"max\":%d}",
                fighter.id, fighter.x, fighter.y, fighter.health, fighter.maxHealth));
        System.out.println("[server] " + fighter.id + " respawned at base " + base.getX() + "," + base.getY());
    }

    /** The team's starting base if the team still owns it, otherwise a random base the team owns. */
    private Base chooseRespawnBase(String team) {
        Base home = homeBases.get(team);
        if (home != null && team.equals(home.getTeam())) {
            return home;
        }
        List<Base> owned = new ArrayList<>();
        for (MapObject object : map.getObjects()) {
            if (object instanceof Base base && team.equals(base.getTeam())) {
                owned.add(base);
            }
        }
        return owned.isEmpty() ? null : owned.get(random.nextInt(owned.size()));
    }

    // ------------------------------------------------------------------ helpers

    private void broadcastHealth(Fighter fighter) {
        broadcast.accept(healthMessage(fighter));
    }

    private String healthMessage(Fighter fighter) {
        return String.format("{\"type\":\"health\",\"target\":\"%s\",\"hp\":%d,\"max\":%d}",
                fighter.id, fighter.health, fighter.maxHealth);
    }

    /** "left" = milliseconds until a timed state ends by itself. */
    private String stateMessage(Fighter fighter) {
        return String.format("{\"type\":\"tankState\",\"target\":\"%s\",\"state\":\"%s\",\"left\":%d}",
                fighter.id, fighter.states.getState().getName(), fighter.states.getState().millisLeft());
    }

    private String weaponMessage(Fighter fighter) {
        return String.format("{\"type\":\"weaponState\",\"target\":\"%s\",\"state\":\"%s\",\"left\":%d}",
                fighter.id, fighter.states.getWeaponState().getName(), fighter.states.getWeaponState().millisLeft());
    }

    private String inventoryMessage(Fighter fighter) {
        return String.format("{\"type\":\"inventory\",\"target\":\"%s\",\"medkits\":%d}", fighter.id, fighter.medkits);
    }

    /** One built tank per type, used only for its stats (size, health, cannon). */
    private Tank stats(String tankType) {
        return tankStats.computeIfAbsent(tankType, tankFactory::createTank);
    }

    private Rectangle tankBounds(Fighter fighter) {
        int size = stats(fighter.tankType).getSize();
        return new Rectangle(fighter.x, fighter.y, size, size);
    }

    private Rectangle2D pelletBounds(Bullet bullet) {
        double r = bullet.cannon.getBulletRadius();
        return new Rectangle2D.Double(bullet.x - r, bullet.y - r, r * 2, r * 2);
    }

    private static Rectangle bounds(MapObject object) {
        return new Rectangle(object.getX(), object.getY(), object.getWidth(), object.getHeight());
    }

    private static String find(Pattern pattern, String message) {
        if (message == null) {
            return null;
        }
        Matcher matcher = pattern.matcher(message);
        return matcher.find() ? matcher.group(1) : null;
    }
}
