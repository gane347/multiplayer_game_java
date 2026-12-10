package server;

import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;
import java.awt.geom.Point2D;
import shared.map.MapFacade;
import shared.map.TankMapObjectAdapter;
import server.npc.NpcNavigator;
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
import server.pickup.RewindSlot;
import shared.map.Base;
import shared.map.MapObject;
import shared.map.Wall;
import shared.tank.Cannon;
import shared.tank.Engine;
import server.npc.NpcTank;
import server.npc.TankGroup;
import server.npc.NpcOrder;
import server.npc.NpcOrder.Mode;
import server.npc.interpreter.*;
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

    private static final Pattern ID_PATTERN = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern X_PATTERN = Pattern.compile("\"x\"\\s*:\\s*(-?\\d+)");
    private static final Pattern Y_PATTERN = Pattern.compile("\"y\"\\s*:\\s*(-?\\d+)");
    private static final Pattern TEAM_PATTERN = Pattern.compile("\"team\"\\s*:\\s*\"(red|blue)\"");
    private static final Pattern TANK_PATTERN = Pattern.compile("\"tank\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern READY_PATTERN = Pattern.compile("\"ready\"\\s*:\\s*(true|false)");
    private static final Pattern ANGLE_PATTERN = Pattern.compile("\"angle\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)");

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
    private final MapFacade mapFacade;
    private final java.util.Map<String, Artifact> artifacts;
    private final ArtifactSlot artifactSlots = new CamouflageSlot();
    private final TankFactory tankFactory = new DefaultTankFactory();
    private final shared.tank.TankAbstractFactory neutralFactory = new shared.tank.NeutralTankAbstractFactory();
    private final shared.tank.TankAbstractFactory redFactory = new shared.tank.RedTankAbstractFactory();
    private final shared.tank.TankAbstractFactory blueFactory = new shared.tank.BlueTankAbstractFactory();
    private final java.util.Map<String, Tank> tankStats = new HashMap<>();
    private final java.util.Map<String, Base> homeBases = new HashMap<>();
    private final List<TankGroup> npcGroups = new ArrayList<>();
    private final List<Base> bases = new ArrayList<>();
    private final BehaviorInterpreter behavior = BehaviorInterpreter.load();
    private int nextNpcNumber = 1;
    private boolean matchStarted;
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
        this(map, broadcast, new java.util.concurrent.ConcurrentHashMap<>());
    }

    Combat(shared.map.AbstractMap map, Consumer<String> broadcast, java.util.Map<String, Artifact> artifacts) {
        this.artifacts = artifacts;
        this.mapFacade = new MapFacade(map);
        artifactSlots.setNextChain(new MedicBagSlot())
                .setNextChain(new AmmoBoxSlot())
                .setNextChain(new RewindSlot())
                .setNextChain(new PassThroughSlot());
        this.map = map;
        this.broadcast = broadcast;
        for (MapObject object : map.getObjects()) {
            if (object instanceof Base b) bases.add(b);
            if (object instanceof Wall) {
                walls.add(bounds(object));
            } else if (object instanceof Base base && base.getTeam() != null) {
                homeBases.put(base.getTeam(), base);   // each team's starting base
            }
        }
        // Every non-starting base owns one Composite group with exactly two NPC leaves.
        for (MapObject object : map.getObjects()) {
            if (object instanceof Base base && !homeBases.containsValue(base)) {
                TankGroup group = new TankGroup(base, bases);
                for (int i = 0; i < 2; i++) {
                    NpcTank npc = new NpcTank("npc-" + nextNpcNumber++, base, i * Math.PI);
                    group.add(npc);
                    createNpcFighter(npc, effectiveBaseTeam(base));
                }
                npcGroups.add(group);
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

    synchronized boolean isTeamAllowed(String id,String team) {
        Fighter fighter=fighters.get(id);
        return (team==null || isPlayerTeam(team))
                && (fighter==null || !fighter.teamLocked || java.util.Objects.equals(fighter.team,team));
    }

    /** Keeps the server's copy of a player's tank, team and position up to date. */
    synchronized boolean onPosition(String message) {
        return onPosition(message, () -> {});
    }
    synchronized boolean onPosition(String message, Runnable accepted) {
        String id = find(ID_PATTERN, message);
        String team = find(TEAM_PATTERN, message);
        String tankType = find(TANK_PATTERN, message);
        if (id == null || id.startsWith("npc-") || team == null || tankType == null || !tankFactory.getTankTypes().contains(tankType)) {
            return false;
        }
        Fighter fighter = fighters.get(id);
        if (fighter != null && fighter.npc) return false;
        if (fighter == null) {
            fighter = new Fighter(this, id);
            fighter.tankType = tankType;
            fighter.maxHealth = stats(tankType).getMaxHealth();
            fighter.health = fighter.maxHealth;
            fighters.put(id, fighter);
            broadcastHealth(fighter);
        }
        String epoch = find(Pattern.compile("\"epoch\"\\s*:\\s*(\\d+)"), message);
        if (!Long.toString(fighter.rewindEpoch).equals(epoch == null ? "0" : epoch)) return false;
        if (!fighter.states.getState().canMove()) {
            return false;   // a destroyed or healing tank doesn't move
        }
        if (fighter.teamLocked && !team.equals(fighter.team)) return false;
        if (!java.util.Objects.equals(fighter.team, team) || !fighter.ready
                || !"true".equals(find(READY_PATTERN, message))) fighter.clearRewindHistory();
        fighter.team = team;
        fighter.ready = "true".equals(find(READY_PATTERN, message));
        if (!matchStarted) {
            List<Fighter> humans = fighters.values().stream().filter(f -> !f.npc).toList();
            if (humans.size() >= 2 && humans.stream().allMatch(f -> f.ready)) {
                matchStarted=true;
                for(Fighter human:humans) human.teamLocked=true;
            }
        }
        if(matchStarted && fighter.ready)fighter.teamLocked=true;
        String x = find(X_PATTERN, message);
        String y = find(Y_PATTERN, message);
        if (x != null && y != null) {
            fighter.x = Integer.parseInt(x);
            fighter.y = Integer.parseInt(y);
        }
        String hull = find(Pattern.compile("\"hull\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)"), message);
        String turret = find(Pattern.compile("\"turret\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)"), message);
        if (hull != null) fighter.hullAngle = Double.parseDouble(hull);
        if (turret != null) fighter.turretAngle = Double.parseDouble(turret);
        if (!tankType.equals(fighter.tankType)) {
            fighter.clearRewindHistory();
            // Switching tank keeps the same share of health, e.g. half health stays half health.
            int newMax = stats(tankType).getMaxHealth();
            fighter.health = Math.max(1, (int) Math.round(fighter.health * (double) newMax / fighter.maxHealth));
            fighter.maxHealth = newMax;
            fighter.tankType = tankType;
            broadcastHealth(fighter);
        }
        accepted.run();
        return true;
    }

    /** A player asks to fire. The server decides whether the shot happens. */
    synchronized void onFire(String message) {
        Fighter fighter = fighters.get(find(ID_PATTERN, message));
        String angleText = find(ANGLE_PATTERN, message);
        if (fighter == null || fighter.npc || angleText == null) {
            return;
        }
        fire(fighter, Double.parseDouble(angleText), System.currentTimeMillis());
    }

    private void fire(Fighter fighter, double angle, long now) {
        if (!fighter.canBeHit() || !fighter.states.getState().canFire()) return;
        Tank tank = stats(fighter.tankType);
        Cannon cannon = tank.getCannon();
        long reloadMillis = Math.round(cannon.getReloadMillis() * fighter.states.getWeaponState().reloadMultiplier());
        if (now - fighter.lastShotMillis < reloadMillis - RELOAD_TOLERANCE_MILLIS) {
            return;   // still reloading
        }
        fighter.lastShotMillis = now;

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
        if (fighter != null && !fighter.npc && fighter.canBeHit()) {
            fighter.states.useMedkit();
        }
    }

    synchronized boolean onUseRewind(String message) {
        Fighter fighter = fighters.get(find(ID_PATTERN, message));
        return fighter != null && !fighter.npc && fighter.rewind(System.nanoTime(), false);
    }

    synchronized boolean pickUpArtifact(String id, String artifactId) {
        Fighter fighter = fighters.get(id);
        Artifact artifact = artifacts.get(artifactId);
        if (!canPickUp(id) || artifact == null || !tankBounds(fighter).intersects(bounds(artifact))
                || !artifacts.remove(artifactId, artifact)) return false;
        broadcast.accept(String.format("{\"type\":\"artifactRemove\",\"artifactId\":\"%s\",\"by\":\"%s\"}", artifactId,id));
        onArtifactPicked(id, artifact);
        return true;
    }

    synchronized boolean canPickUp(String id) {
        Fighter fighter = fighters.get(id);
        return fighter != null && !fighter.npc && fighter.canBeHit() && fighter.states.getState().canPickUp();
    }

    synchronized void onArtifactPicked(String id, Artifact artifact) {
        Fighter fighter = fighters.get(id);
        if (fighter != null) {
            artifactSlots.handle(artifact, fighter.states);
        }
    }

    synchronized void removePlayer(String id) {
        if (id != null) {
            if (fighters.containsKey(id) && !fighters.get(id).npc) fighters.remove(id);
            if(fighters.values().stream().noneMatch(f->!f.npc))matchStarted=false;
        }
    }

    /** Destroyed and camouflaged tanks can't capture bases. */
    synchronized boolean canCapture(String id) {
        Fighter fighter = fighters.get(id);
        return fighter != null && !fighter.npc && fighter.canBeHit() && fighter.states.getState().canCapture();
    }

    /** Brings a player who just joined up to date with everyone's health. */
    synchronized void sendStateTo(Consumer<String> client) {
        for (Fighter fighter : fighters.values()) {
            if (fighter.npc) {
                if (fighter.ready) {
                    client.accept(String.format(Locale.ROOT,
                            "{\"type\":\"position\",\"id\":\"%s\",\"x\":%d,\"y\":%d,\"team\":\"%s\",\"tank\":\"%s\",\"engine\":\"%s\",\"ready\":true,\"hull\":%.4f,\"turret\":%.4f}",
                            fighter.id, fighter.x, fighter.y, fighter.team, fighter.tankType,
                            npcEngine(fighter), fighter.hullAngle, fighter.turretAngle));
                }
                client.accept(healthMessage(fighter));
                client.accept(stateMessage(fighter));
                client.accept(weaponMessage(fighter));
                if (!fighter.ready) client.accept(String.format("{\"type\":\"died\",\"target\":\"%s\"}",fighter.id));
            } else {
                if (fighter.rewindEpoch > 0) client.accept(rewindMessage(fighter));
                client.accept(healthMessage(fighter));
                client.accept(stateMessage(fighter));
                client.accept(weaponMessage(fighter));
            }
        }
    }

    // ------------------------------------------------------------------ simulation

    private synchronized void tick() {
        long now = System.nanoTime();
        double seconds = lastTickNanos == 0 ? TICK_MILLIS / 1000.0 : (now - lastTickNanos) / 1e9;
        lastTickNanos = now;
        seconds = Math.min(seconds, 0.1);

        updateNpcGroups(seconds, System.currentTimeMillis());

        Iterator<Bullet> iterator = bullets.iterator();
        while (iterator.hasNext()) {
            if (advance(iterator.next(), seconds)) {
                iterator.remove();
            }
        }

        // Timed states (healing, camouflage, dead, rapid fire) end by themselves.
        for (Fighter fighter : fighters.values()) {
            if (!fighter.npc || fighter.ready) fighter.states.update();
            fighter.remember(now);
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
        if (bullet.x < 0 || bullet.y < 0 || bullet.x > map.getWidth() || bullet.y > map.getHeight()) {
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
        fighter.clearRewindHistory();
        fighter.rewindCharges = 0;
        broadcast.accept(inventoryMessage(fighter));
        broadcast.accept(String.format("{\"type\":\"died\",\"target\":\"%s\",\"by\":\"%s\"}", fighter.id, attackerId));
        System.out.println("[server] " + attackerId + " destroyed " + fighter.id);
        if (fighter.npc) {
            fighter.ready = false;
            fighter.controller.setTargetId(null);
            fighter.controller.setRespawnAt(System.currentTimeMillis() + 30_000);
        } else {
            fighter.states.destroyed();
        }
    }

    /** Called by DeadState when the 5 s are over and the team still has a base. */
    void respawn(Fighter fighter) {
        fighter.clearRewindHistory();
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
    Base chooseRespawnBase(String team) {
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


    private String effectiveBaseTeam(Base base) {
        return base.getTeam() == null ? "neutral" : base.getTeam();
    }

    private void createNpcFighter(NpcTank npc, String team) {
        String[] types = tankFactory.getTankTypes().toArray(String[]::new);
        String type = types[random.nextInt(types.length)];
        String engine = Engine.TYPES.get(random.nextInt(Engine.TYPES.size()));
        Tank tank = buildNpcTank(team,type,engine);
        Fighter fighter = new Fighter(this, npc.getId());
        fighter.npc = true;
        fighter.controller = npc;
        fighter.team = team;
        fighter.tankType = type;
        fighter.npcTank = tank;
        fighter.maxHealth = tank.getMaxHealth();
        fighter.health = fighter.maxHealth;
        fighter.ready = true;
        Base base = npc.getAssignedBase();
        double half = tank.getSize()/2.0;
        NpcNavigator nav = navigator(fighter);
        Point2D.Double spawn = null;
        double cx=base.getX()+base.getWidth()/2.0, cy=base.getY()+base.getHeight()/2.0;
        // Search outward from the base; never spawn inside a wall or another live tank.
        for(int radius=0;radius<=110 && spawn==null;radius+=5) {
            for(int i=0;i<24;i++){
                double angle=npc.getPatrolAngle()+i*Math.PI/12;
                Point2D.Double p=new Point2D.Double(cx+Math.cos(angle)*radius,cy+Math.sin(angle)*radius);
                if(nav.free(p)){spawn=p;break;}
            }
        }
        if(spawn==null) {
            fighter.ready=false;
            npc.setRespawnAt(System.currentTimeMillis()+1000);
            fighters.put(fighter.id,fighter);
            return;
        }
        fighter.preciseX=spawn.x-half; fighter.preciseY=spawn.y-half;
        syncPosition(fighter);
        fighter.hullAngle = npc.getPatrolAngle();
        fighter.turretAngle = fighter.hullAngle;
        npc.setRespawnAt(0);
        fighters.put(fighter.id, fighter);
        broadcastNpcPosition(fighter, engine);
        broadcast.accept(String.format("{\"type\":\"respawn\",\"target\":\"%s\",\"px\":%d,\"py\":%d,\"hp\":%d,\"max\":%d}",
                fighter.id,fighter.x,fighter.y,fighter.health,fighter.maxHealth));
        broadcastHealth(fighter);
        broadcast.accept(stateMessage(fighter));
        broadcast.accept(weaponMessage(fighter));
        broadcast.accept(inventoryMessage(fighter));
    }

    private void broadcastNpcPosition(Fighter fighter, String engine) {
        broadcast.accept(String.format(Locale.ROOT,
                "{\"type\":\"position\",\"id\":\"%s\",\"x\":%d,\"y\":%d,\"team\":\"%s\",\"tank\":\"%s\",\"engine\":\"%s\",\"ready\":true,\"hull\":%.4f,\"turret\":%.4f}",
                fighter.id, fighter.x, fighter.y, fighter.team, fighter.tankType, engine,
                fighter.hullAngle, fighter.turretAngle));
    }

    /** Parse and interpret player chat on the authoritative server. */
    synchronized String interpretNpcCommand(String playerId, String text) {
        Fighter issuer = fighters.get(playerId);
        try {
            return NpcCommandParser.parse(text).interpret(new CommandContext() {
                @Override public String issue(int groupBase, Mode mode, int destinationBase) {
                    if (issuer == null || issuer.npc || !issuer.ready || !isPlayerTeam(issuer.team))
                        throw new IllegalArgumentException("Join a team and ready up before issuing NPC commands");
                    return issueOrder(issuer, groupBase, mode, destinationBase);
                }
                @Override public String history(int groupBase, String action) {
                    if (issuer == null || issuer.npc || !issuer.ready || !isPlayerTeam(issuer.team))
                        throw new IllegalArgumentException("Join a team and ready up before issuing NPC commands");
                    return groupHistory(issuer, groupBase, action);
                }
                @Override public String list() { return listBases(issuer == null ? null : issuer.team); }
            });
        } catch (IllegalArgumentException ex) { return "NPC command rejected: " + ex.getMessage(); }
    }

    private boolean isPlayerTeam(String team) { return "red".equals(team) || "blue".equals(team); }
    private int baseNumber(Base b) { return bases.indexOf(b) + 1; }
    private Base numberedBase(int n) {
        if (n < 1 || n > bases.size()) throw new IllegalArgumentException("Unknown base B" + n);
        return bases.get(n - 1);
    }
    private String listBases(String team) {
        StringBuilder result = new StringBuilder("Bases and NPC groups:");
        for (Base base : bases) {
            result.append("\nB").append(baseNumber(base)).append(" — ").append(effectiveBaseTeam(base))
                  .append(" (").append(base.getX()).append(", ").append(base.getY()).append(")");
            TankGroup group = npcGroups.stream().filter(g -> g.getAssignedBase() == base).findFirst().orElse(null);
            if (group == null) result.append(" — starting base; no group");
            else if (team!=null && team.equals(base.getTeam())) {
                if (group.synchronizeOwnership()) resetGroupRoutes(group);
                NpcOrder order = group.getOrder();
                result.append(" — YOUR GROUP: ").append(order == null || !team.equals(order.team()) ? "PATROL HOME" : order.mode());
                if (order != null && team.equals(order.team()) && order.destination() != null)
                    result.append(" B").append(baseNumber(order.destination()));
                if (order != null && team.equals(order.team()) && order.mode() == Mode.FOLLOW)
                    result.append(" ").append(order.issuer());
            } else result.append(" — unavailable");
        }
        return result.toString();
    }

    private String issueOrder(Fighter issuer, int selector, Mode mode, int destinationNumber) {
        Base selected = selector == 0 ? null : numberedBase(selector);
        Base destination = destinationNumber == 0 ? null : numberedBase(destinationNumber);
        if (mode == Mode.PATROL && destination != null && !issuer.team.equals(destination.getTeam()))
            throw new IllegalArgumentException("Patrol destination must belong to your team");
        if (mode == Mode.CAPTURE && destination != null && issuer.team.equals(destination.getTeam()))
            throw new IllegalArgumentException("Your team already owns that base");
        if (mode == Mode.CAPTURE && destination == null && bases.stream().allMatch(b -> issuer.team.equals(b.getTeam())))
            throw new IllegalArgumentException("Your team already owns every base");
        List<TankGroup> selectedGroups = npcGroups.stream()
                .filter(g -> issuer.team.equals(g.getAssignedBase().getTeam()))
                .filter(g -> selected == null || selected == g.getAssignedBase()).toList();
        if (selectedGroups.isEmpty()) throw new IllegalArgumentException("No friendly NPC group matches. Capture a neutral base first.");
        for (TankGroup group : selectedGroups)
            { group.issueOrder(new NpcOrder(mode, issuer.team, issuer.id, destination));
              resetGroupRoutes(group); }
        return "Order accepted: " + mode + (destination == null ? "" : " B" + baseNumber(destination))
                + " for " + selectedGroups.stream().map(g -> "B" + baseNumber(g.getAssignedBase()))
                    .collect(java.util.stream.Collectors.joining(", "));
    }

    private String groupHistory(Fighter issuer, int selector, String action) {
        Base selected = selector == 0 ? null : numberedBase(selector);
        java.util.Set<String> friendly = new java.util.HashSet<>();
        for (Fighter f : fighters.values()) if (!f.npc && issuer.team.equals(f.team)) friendly.add(f.id);
        List<String> results = new ArrayList<>();
        for (TankGroup group : npcGroups) {
            if (!issuer.team.equals(group.getAssignedBase().getTeam())
                    || (selected != null && selected != group.getAssignedBase())) continue;
            if (group.synchronizeOwnership()) resetGroupRoutes(group);
            String result = action.equals("history") ? group.historySummary()
                    : group.restoreOrder(action.equals("redo"), friendly);
            if (result.startsWith("undone") || result.startsWith("redone")) resetGroupRoutes(group);
            results.add("B" + baseNumber(group.getAssignedBase()) + ": " + result);
        }
        if (results.isEmpty()) throw new IllegalArgumentException("No friendly NPC group matches");
        return String.join("\n", results);
    }

    private void changeOrder(TankGroup group, NpcOrder order) {
        group.setOrder(order);
        resetGroupRoutes(group);
    }

    private void resetGroupRoutes(TankGroup group) {
        for (NpcTank npc : group.getTanks()) {
            Fighter fighter = fighters.get(npc.getId());
            if (fighter != null) resetRoute(fighter);
            npc.setTargetId(null);
        }
    }

    /** Explicit capture orders use one destination; automatic orders advance to the next non-owned base. */
    private Base captureDestination(TankGroup group, NpcOrder order) {
        if (order.destination() != null) return order.destination();
        Base home = group.getAssignedBase();
        return bases.stream().filter(b -> !order.team().equals(b.getTeam()))
                .min(java.util.Comparator.comparingDouble(b ->
                    Point2D.distance(home.getX(),home.getY(),b.getX(),b.getY()))).orElse(null);
    }

    private boolean npcCanCaptureAt(Fighter fighter, Rectangle area) {
        if (!isPlayerTeam(fighter.team)) return false;
        for (TankGroup group : npcGroups) {
            if (group.getAssignedBase() != fighter.controller.getAssignedBase()) continue;
            if (group.synchronizeOwnership()) resetGroupRoutes(group);
            NpcOrder order = group.getOrder();
            if (order == null || order.mode() != Mode.CAPTURE || !order.team().equals(fighter.team)
                    || !order.team().equals(group.getAssignedBase().getTeam())) return false;
            Base dest = captureDestination(group, order);
            return dest != null && !order.team().equals(dest.getTeam()) && bounds(dest).equals(area);
        }
        return false;
    }

    private void updateNpcGroups(double seconds, long now) {
        for (TankGroup group : npcGroups) {
            Base home = group.getAssignedBase();
            String team = effectiveBaseTeam(home);
            List<NpcTank> members = group.getTanks();
            if (group.synchronizeOwnership()) resetGroupRoutes(group);
            NpcOrder order = group.getOrder();
            if (order != null && !team.equals(order.team())) { changeOrder(group,null); order=null; }
            for (NpcTank npc : members) {
                Fighter fighter = fighters.get(npc.getId());
                if (!team.equals(fighter.team)) {
                    fighter.clearRewindHistory();
                    fighter.team = team;
                    fighter.npcTank = buildNpcTank(team,fighter.tankType,npcEngine(fighter));
                    group.setTargetId(null);
                    resetRoute(fighter);
                    if (fighter.ready) broadcastNpcPosition(fighter,npcEngine(fighter));
                }
                if (!fighter.ready && now >= npc.getRespawnAt()) createNpcFighter(npc,team);
            }

            Base duty = home;
            Base capture = null;
            Fighter leader = null;
            Mode mode = order == null ? Mode.PATROL : order.mode();
            if (mode == Mode.PATROL && order != null && order.destination() != null) {
                if (team.equals(order.destination().getTeam())) duty = order.destination();
                else { changeOrder(group,null); order=null; }
            }
            if (mode == Mode.FOLLOW) {
                leader = fighters.get(order.issuer());
                if (leader == null || !team.equals(leader.team)) {
                    changeOrder(group,null); order=null; mode=Mode.PATROL; leader=null;
                } else if (!leader.canBeHit()) {
                    // Temporarily return home while the commander respawns; retain the order.
                    leader=null; mode=Mode.PATROL;
                }
            }
            if (mode == Mode.CAPTURE) {
                capture = captureDestination(group,order);
                if (capture == null || team.equals(capture.getTeam())) {
                    // Explicit capture succeeds: guard the newly acquired base; auto capture keeps going.
                    NpcOrder next = capture == null ? null : new NpcOrder(Mode.PATROL,team,order.issuer(),capture);
                    changeOrder(group,next); order=next; mode=Mode.PATROL;
                    if(capture!=null) duty=capture;
                    capture=null;
                }
            }

            Fighter defender = mode == Mode.PATROL ? capturingEnemyOnBase(duty,team)
                    : mode == Mode.CAPTURE ? capturingEnemyOnBase(capture,team) : null;
            Fighter target = defender;
            Fighter old = fighters.get(group.getTargetId());
            if (target == null && validMissionTarget(old, team, mode, duty, capture, leader, members))
                target=old;
            if (target == null) {
                if (mode == Mode.HUNT) {
                    // Global search only for enemy human players, respecting concealment.
                    target=nearestHuntTarget(team,members);
                } else {
                    for (NpcTank npc : members) {
                        Fighter observer=fighters.get(npc.getId());
                        if (!observer.ready) continue;
                        target=nearestVisibleEnemy(observer,team,mode==Mode.PATROL?duty:null,
                                mode==Mode.FOLLOW?leader:null);
                        if(target!=null) break;
                    }
                }
            }

            String targetId=target==null?null:target.id;
            boolean changed=!java.util.Objects.equals(group.getTargetId(),targetId);
            group.setTargetId(targetId);
            for (NpcTank npc : members) {
                Fighter fighter = fighters.get(npc.getId());
                if(!fighter.ready) continue;
                npc.setTargetId(targetId);
                if(changed)resetRoute(fighter);
                boolean inRange = target != null && center(fighter).distance(center(target)) <= preferredRange(fighter)
                        && clearLineOfSight(center(fighter), center(target));
                BehaviorAction action = behavior.interpret(new NpcContext(defender!=null,target!=null,inRange,
                        distanceToBase(fighter,duty)>patrolRadius(duty),mode==Mode.FOLLOW,mode==Mode.HUNT,
                        mode==Mode.CAPTURE,100.0*fighter.health/fighter.maxHealth));
                switch (action) {
                    case SHOOT -> {
                        if(target!=null && visibleEnemy(target,team)) {
                            resetRoute(fighter); aimAndFire(fighter,target,seconds,now);
                        } else patrolNpc(fighter,duty,seconds,now);
                    }
                    case DEFEND, PURSUE -> {
                        if(target!=null && visibleEnemy(target,team)) attackNpc(fighter,target,seconds,now);
                        else patrolNpc(fighter,duty,seconds,now);
                    }
                    case RETURN -> travelToBase(fighter,duty,seconds,now,false);
                    case RETREAT -> {
                        if(distanceToBase(fighter,home)>patrolRadius(home))travelToBase(fighter,home,seconds,now,false);
                        else resetRoute(fighter);
                    }
                    case PATROL -> patrolNpc(fighter,duty,seconds,now);
                    case FOLLOW -> { if(leader!=null) escortNpc(fighter,leader,seconds,now); else patrolNpc(fighter,duty,seconds,now); }
                    case HUNT -> exploreNpc(fighter,seconds,now);
                    case CAPTURE -> { if(capture!=null) travelToBase(fighter,capture,seconds,now,true); else patrolNpc(fighter,duty,seconds,now); }
                }
                collectNpcArtifacts(fighter);
                if(fighter.health<=fighter.maxHealth/2) fighter.rewind(System.nanoTime(), true);
                if(fighter.health<=fighter.maxHealth/2 && fighter.medkits>0)fighter.states.useMedkit();
                if(now-fighter.lastNpcBroadcastMillis>=48){
                    broadcastNpcPosition(fighter,npcEngine(fighter));fighter.lastNpcBroadcastMillis=now;
                }
            }
        }
    }

    private boolean validMissionTarget(Fighter target, String team, Mode mode, Base duty, Base capture,
                                       Fighter leader, List<NpcTank> members) {
        if (!visibleEnemy(target,team)) return false;
        if (mode == Mode.HUNT) return !target.npc && isPlayerTeam(target.team);
        if (mode == Mode.PATROL && distanceToBase(target,duty)>=340) return false;
        if (mode == Mode.FOLLOW && (leader==null || center(target).distance(center(leader))>=340)) return false;
        if (mode == Mode.CAPTURE && capture!=null && distanceToBase(target,capture)<340) return true;
        return members.stream().map(n->fighters.get(n.getId())).anyMatch(f->f.ready &&
                center(f).distance(center(target))<340);
    }

    private Fighter nearestHuntTarget(String team,List<NpcTank> members) {
        Fighter best=null; double distance=Double.MAX_VALUE;
        for(Fighter target:fighters.values()) {
            if(target.npc || !isPlayerTeam(target.team) || !visibleEnemy(target,team))continue;
            for(NpcTank n:members) {
                Fighter f=fighters.get(n.getId());
                if(f.ready && center(f).distance(center(target))<distance) {
                    best=target; distance=center(f).distance(center(target));
                }
            }
        }
        return best;
    }

    private double preferredRange(Fighter f) { return Math.min(f.npcTank.getCannon().getRange()*0.72,185); }
    private double patrolRadius(Base b) { return Math.max(b.getWidth(),b.getHeight())*0.5+55; }

    /** Try reachable free points rather than expensive searches into a tank-occupied point. */
    private Point2D.Double approachPoint(Fighter f, Point2D.Double goal, double radius, NpcNavigator nav) {
        Point2D.Double from=center(f);
        if(nav.free(goal))return goal;
        Point2D.Double best=null; double bestDistance=Double.MAX_VALUE;
        for(int i=0;i<16;i++){
            double angle=i*Math.PI/8;
            Point2D.Double p=new Point2D.Double(goal.x+Math.cos(angle)*radius,goal.y+Math.sin(angle)*radius);
            if(nav.free(p) && from.distance(p)<bestDistance){best=p;bestDistance=from.distance(p);}
        }
        return best;
    }

    private void travelTo(Fighter f, Point2D.Double destination, double seconds, long now, double speed) {
        if(now>=f.nextPlan && (f.goal==null || f.goal.distance(destination)>30 || f.path.isEmpty())){
            NpcNavigator nav=navigator(f);
            Point2D.Double goal=approachPoint(f,destination,Math.max(35,stats(f.tankType).getSize()+10),nav);
            f.goal=destination;
            f.path=goal==null?new ArrayList<>():nav.path(center(f),goal);
            f.nextPlan=now+500;
        }
        followRoute(f,seconds,speed,now);
        f.turretAngle=turnAngle(f.turretAngle,f.hullAngle,1.0*seconds);
    }

    private void travelToBase(Fighter f,Base base,double seconds,long now,boolean capture) {
        if(capture && tankBounds(f).intersects(bounds(base))) {
            resetRoute(f); return; // Hold the capture area until the normal 4-second timer completes.
        }
        Point2D.Double dest = new Point2D.Double(base.getX()+base.getWidth()/2.0,base.getY()+base.getHeight()/2.0);
        if(!capture && center(f).distance(dest)<patrolRadius(base)*0.7){
            resetRoute(f); patrolNpc(f,base,seconds,now); return;
        }
        if(capture && now>=f.nextPlan && (f.goal==null || f.goal.distance(dest)>30 || f.path.isEmpty())) {
            NpcNavigator nav=navigator(f);
            if(!nav.free(dest)){
                Point2D.Double best=null; double distance=Double.MAX_VALUE;
                // Aim for any free point inside the capture zone, including its edge.
                for(int y=base.getY()+3;y<base.getY()+base.getHeight();y+=8)
                    for(int x=base.getX()+3;x<base.getX()+base.getWidth();x+=8){
                        Point2D.Double p=new Point2D.Double(x,y);
                        if(nav.free(p) && center(f).distance(p)<distance){best=p;distance=center(f).distance(p);}
                    }
                if(best!=null)dest=best;
            }
        }
        travelTo(f,dest,seconds,now,1.0);
    }

    private void escortNpc(Fighter f,Fighter leader,double seconds,long now) {
        Point2D.Double from=center(f),to=center(leader);
        if(from.distance(to)<85) { resetRoute(f); return; }
        double angle=Math.atan2(from.y-to.y,from.x-to.x);
        Point2D.Double goal=new Point2D.Double(to.x+Math.cos(angle)*65,to.y+Math.sin(angle)*65);
        travelTo(f,goal,seconds,now,1.0);
    }

    private void exploreNpc(Fighter f,double seconds,long now) {
        if(f.path.isEmpty() && now>=f.nextPlan) {
            Base base=bases.get(random.nextInt(bases.size()));
            Point2D.Double goal=new Point2D.Double(base.getX()+base.getWidth()/2.0+(random.nextDouble()-.5)*140,
                    base.getY()+base.getHeight()/2.0+(random.nextDouble()-.5)*140);
            travelTo(f,goal,seconds,now,1.0);
        } else {
            followRoute(f,seconds,1.0,now);
            f.turretAngle=turnAngle(f.turretAngle,f.hullAngle,1.0*seconds);
        }
    }

    private Tank buildNpcTank(String team,String type,String engine){
        Tank tank=(switch(team){
            case "red" -> redFactory;
            case "blue" -> blueFactory;
            default -> neutralFactory;
        }).createTank(type);
        tank.setEngine(Engine.create(engine));
        return tank;
    }

    private String npcEngine(Fighter fighter) { return fighter.npcTank.getEngine().getType(); }

    private boolean visibleEnemy(Fighter candidate, String team) {
        return candidate!=null && candidate.canBeHit() && !team.equals(candidate.team)
            && candidate.states.getState().visibility()>=1f
            && mapFacade.getTerrainAt(new TankMapObjectAdapter(stats(candidate.tankType),candidate.x,candidate.y)).getOpacity()>=1f;
    }

    synchronized String singleOccupyingTeam(Rectangle area) {
        String occupying=null;
        for(Fighter f:fighters.values()){
            if(!f.canBeHit() || !f.states.getState().canCapture() || !tankBounds(f).intersects(area))continue;
            if(f.npc && !npcCanCaptureAt(f, area)) continue;
            if(occupying!=null && !occupying.equals(f.team))return null;
            occupying=f.team;
        }
        return occupying;
    }

    synchronized String capturingActor(Rectangle area, String team) {
        if(!team.equals(singleOccupyingTeam(area)))return null;
        for(Fighter f:fighters.values()) {
            if(team.equals(f.team) && f.canBeHit() && f.states.getState().canCapture()
                    && tankBounds(f).intersects(area) && (!f.npc || npcCanCaptureAt(f,area))) return f.id;
        }
        return null;
    }

    private Fighter capturingEnemyOnBase(Base base, String team) {
        Rectangle area=bounds(base);
        String occupying=singleOccupyingTeam(area);
        if(occupying==null || occupying.equals(team))return null;
        for(Fighter candidate:fighters.values())
            if(occupying.equals(candidate.team) && visibleEnemy(candidate,team)
                && (!candidate.npc || npcCanCaptureAt(candidate, area))
                && candidate.states.getState().canCapture() && tankBounds(candidate).intersects(area))return candidate;
        return null;
    }

    private Fighter nearestVisibleEnemy(Fighter observer, String team, Base base, Fighter leader) {
        Fighter best=null; double bestDistance=Double.MAX_VALUE;
        Point2D.Double origin=center(observer);
        for(Fighter candidate:fighters.values()){
            if(!visibleEnemy(candidate,team) || (base!=null && distanceToBase(candidate,base)>=340)
                    || (leader!=null && center(candidate).distance(center(leader))>=340))continue;
            Point2D.Double target=center(candidate);
            double distance=origin.distance(target);
            double angle=Math.atan2(target.y-origin.y,target.x-origin.x);
            double radius=205+60*Math.max(0,Math.cos(angleDifference(angle,observer.turretAngle)));
            if(distance<=radius && distance<bestDistance && clearLineOfSight(origin,target)){
                best=candidate;bestDistance=distance;
            }
        }
        return best;
    }

    private boolean clearLineOfSight(Point2D a, Point2D b) {
        for(Rectangle wall:walls)if(wall.intersectsLine(a.getX(),a.getY(),b.getX(),b.getY()))return false;
        return true;
    }

    private Point2D.Double center(Fighter f) {
        double half=stats(f.tankType).getSize()/2.0;
        return new Point2D.Double((f.npc?f.preciseX:f.x)+half,(f.npc?f.preciseY:f.y)+half);
    }

    private double distanceToBase(Fighter f, Base base) {
        return center(f).distance(base.getX()+base.getWidth()/2.0,base.getY()+base.getHeight()/2.0);
    }

    private NpcNavigator navigator(Fighter f) {
        List<Rectangle2D> blocks=new ArrayList<>(walls);
        for(Fighter other:fighters.values())if(other.ready && other.canBeHit() && !other.id.equals(f.id))blocks.add(tankBounds(other));
        return new NpcNavigator(map.getWidth(),map.getHeight(),stats(f.tankType).getSize()/2.0,blocks);
    }

    void resetRoute(Fighter f){f.goal=null;f.path.clear();f.nextPlan=0;}

    private void attackNpc(Fighter npc,Fighter target,double seconds,long now){
        Point2D.Double from=center(npc),to=center(target);
        double distance=from.distance(to);
        double preferred=preferredRange(npc);
        if(distance>preferred || !clearLineOfSight(from,to)){
            if(now>=npc.nextPlan && (npc.goal==null || npc.goal.distance(to)>20 || npc.path.isEmpty())){
                NpcNavigator nav=navigator(npc);
                Point2D.Double goal=approachPoint(npc,to,stats(npc.tankType).getSize()/2.0+stats(target.tankType).getSize()/2.0+8,nav);
                npc.goal=to; npc.path=goal==null?new ArrayList<>():nav.path(from,goal); npc.nextPlan=now+500;
            }
            followRoute(npc,seconds,1.0,now);
        } else resetRoute(npc);
        aimAndFire(npc,target,seconds,now);
    }

    private void aimAndFire(Fighter npc,Fighter target,double seconds,long now) {
        Point2D.Double from=center(npc),to=center(target);
        Cannon cannon=npc.npcTank.getCannon();
        double aim=Math.atan2(to.y-from.y,to.x-from.x);
        npc.turretAngle=turnAngle(npc.turretAngle,aim,2.1*seconds);
        double aimError=Math.abs(angleDifference(aim,npc.turretAngle));
        double allowedError=Math.min(0.08,Math.atan2(stats(target.tankType).getSize()/2.0,from.distance(to)));
        if(aimError<allowedError && from.distance(to)<=cannon.getRange()
                && clearLineOfSight(from,to) && visibleEnemy(target,npc.team))
            fire(npc,npc.turretAngle,now);
    }

    private void patrolNpc(Fighter f,Base base,double seconds,long now){
        Point2D.Double from=center(f);
        double cx=base.getX()+base.getWidth()/2.0,cy=base.getY()+base.getHeight()/2.0;
        double radius=Math.max(base.getWidth(),base.getHeight())*0.5+55;
        if(f.states.getState().canMove() && f.path.isEmpty() && now>=f.nextPlan){
            NpcNavigator nav=navigator(f);
            for(int attempt=0;attempt<8;attempt++){
                double angle=random.nextDouble()*Math.PI*2;
                double r=Math.sqrt(random.nextDouble())*radius;
                Point2D.Double dest=new Point2D.Double(cx+Math.cos(angle)*r,cy+Math.sin(angle)*r);
                if(!nav.free(dest)||from.distance(dest)<25)continue;
                List<Point2D.Double> route=nav.path(from,dest);
                if(!route.isEmpty() && route.get(route.size()-1).distance(dest)<1){
                    f.goal=dest; f.path=route; break;
                }
            }
            f.nextPlan=now+250;
        }
        followRoute(f,seconds,0.65,now);
        f.turretAngle=turnAngle(f.turretAngle,f.hullAngle,1.0*seconds);
    }

    private void followRoute(Fighter f,double seconds,double speedScale,long now){
        if(!f.states.getState().canMove() || f.path.isEmpty())return;
        Point2D.Double from=center(f), dest=f.path.get(0);
        if(from.distance(dest)<2){f.path.remove(0);return;}
        NpcNavigator nav=navigator(f);
        if(!nav.clear(from,dest)){
            // Moving obstacles invalidate the route. Replan on the next eligible tick.
            f.path.clear();f.nextPlan=now+150;return;
        }
        double desired=Math.atan2(dest.y-from.y,dest.x-from.x);
        f.hullAngle=turnAngle(f.hullAngle,desired,2.6*seconds);
        if(Math.abs(angleDifference(desired,f.hullAngle))>0.025)return;
        f.npcTank.setTerrainStrategy(mapFacade.getTerrainAt(new TankMapObjectAdapter(f.npcTank,f.x,f.y)));
        double step=Math.min(from.distance(dest),f.npcTank.getCurrentSpeed()*62.5*seconds*speedScale*f.states.getState().speedMultiplier());
        Point2D.Double next=new Point2D.Double(from.x+Math.cos(f.hullAngle)*step,from.y+Math.sin(f.hullAngle)*step);
        if(canAdvance(f,from,next)){
            f.preciseX+=next.x-from.x;f.preciseY+=next.y-from.y;syncPosition(f);
        } else {f.path.clear();f.nextPlan=now+150;}
    }

    private boolean canAdvance(Fighter f, Point2D.Double from, Point2D.Double to){
        double half=stats(f.tankType).getSize()/2.0;
        if(to.x<half || to.x>map.getWidth()-half || to.y<half || to.y>map.getHeight()-half)return false;
        List<Rectangle2D> blocks=new ArrayList<>(walls);
        for(Fighter other:fighters.values())if(other!=f && other.canBeHit())blocks.add(tankBounds(other));
        for(Rectangle2D b:blocks){
            Rectangle2D expanded=new Rectangle2D.Double(b.getX()-half+0.001,b.getY()-half+0.001,b.getWidth()+2*half-0.002,b.getHeight()+2*half-0.002);
            if(expanded.contains(from)){
                double before=overlapDepth(expanded,from), after=overlapDepth(expanded,to);
                if(after>=before)return false;
            }else if(expanded.intersectsLine(from.x,from.y,to.x,to.y))return false;
        }
        return true;
    }

    private double overlapDepth(Rectangle2D r, Point2D p){
        if(!r.contains(p))return 0;
        return Math.min(Math.min(p.getX()-r.getMinX(),r.getMaxX()-p.getX()),
                Math.min(p.getY()-r.getMinY(),r.getMaxY()-p.getY()));
    }

    private void syncPosition(Fighter f){f.x=(int)Math.round(f.preciseX);f.y=(int)Math.round(f.preciseY);}

    private void collectNpcArtifacts(Fighter f){
        if(!f.states.getState().canPickUp())return;
        for(Artifact artifact:artifacts.values()){
            if(tankBounds(f).intersects(bounds(artifact)) && artifacts.remove(artifact.getId(),artifact)){
                broadcast.accept(String.format("{\"type\":\"artifactRemove\",\"artifactId\":\"%s\",\"by\":\"%s\"}",artifact.getId(),f.id));
                onArtifactPicked(f.id, artifact);
            }
        }
    }

    private double turnAngle(double current, double target, double maxTurn) {
        return current + Math.max(-maxTurn,Math.min(maxTurn,angleDifference(target,current)));
    }

    private double angleDifference(double target,double current) {
        double difference=(target-current)%(Math.PI*2);
        if(difference>Math.PI) difference-=Math.PI*2;
        if(difference< -Math.PI) difference+=Math.PI*2;
        return difference;
    }

    // ------------------------------------------------------------------ helpers

    void broadcastHealth(Fighter fighter) {
        broadcast.accept(healthMessage(fighter));
    }

    private String healthMessage(Fighter fighter) {
        return String.format("{\"type\":\"health\",\"target\":\"%s\",\"hp\":%d,\"max\":%d}",
                fighter.id, fighter.health, fighter.maxHealth);
    }

    /** "left" = milliseconds until a timed state ends by itself. */
    String stateMessage(Fighter fighter) {
        return String.format("{\"type\":\"tankState\",\"target\":\"%s\",\"state\":\"%s\",\"left\":%d}",
                fighter.id, fighter.states.getState().getName(), fighter.states.getState().millisLeft());
    }

    String weaponMessage(Fighter fighter) {
        return String.format("{\"type\":\"weaponState\",\"target\":\"%s\",\"state\":\"%s\",\"left\":%d}",
                fighter.id, fighter.states.getWeaponState().getName(), fighter.states.getWeaponState().millisLeft());
    }

    String rewindMessage(Fighter f) {
        return String.format(Locale.ROOT,
            "{\"type\":\"rewind\",\"target\":\"%s\",\"px\":%d,\"py\":%d,\"hp\":%d,\"max\":%d,\"hull\":%.4f,\"turret\":%.4f,\"epoch\":%d}",
            f.id, f.x, f.y, f.health, f.maxHealth, f.hullAngle, f.turretAngle, f.rewindEpoch);
    }

    String inventoryMessage(Fighter fighter) {
        return String.format("{\"type\":\"inventory\",\"target\":\"%s\",\"medkits\":%d,\"rewinds\":%d}", fighter.id, fighter.medkits, fighter.rewindCharges);
    }

    /** One built tank per type, used only for its stats (size, health, cannon). */
    private Tank stats(String tankType) {
        return tankStats.computeIfAbsent(tankType, tankFactory::createTank);
    }

    void emit(String message) { broadcast.accept(message); }

    boolean canRestorePosition(Fighter fighter, int x, int y) {
        int size = stats(fighter.tankType).getSize();
        Rectangle spot = new Rectangle(x, y, size, size);
        return x >= 0 && y >= 0 && x <= map.getWidth()-size && y <= map.getHeight()-size
                && walls.stream().noneMatch(spot::intersects)
                && fighters.values().stream().noneMatch(other -> other != fighter && other.canBeHit()
                    && spot.intersects(tankBounds(other)));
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
