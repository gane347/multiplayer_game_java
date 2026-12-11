package client;

import shared.chat.ChatProtocol;
import java.util.function.Consumer;

import java.awt.Point;
import java.awt.Rectangle;
import java.net.URI;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

import shared.artifact.Artifact;
import shared.artifact.ArtifactCollection;
import shared.map.iterator.ArtifactIterator;
import shared.artifact.ArtifactFactory;
import shared.map.DefaultMapObjectAbstractFactory;
import shared.map.MapFacade;
import shared.map.MapObject;
import shared.map.MapObjectAbstractFactory;
import shared.map.TankMapObjectAdapter;
import shared.tank.Engine;
import shared.tank.Tank;
import shared.tank.TankAbstractFactory;
import shared.tank.RedTankAbstractFactory;
import shared.tank.BlueTankAbstractFactory;
import shared.tank.state.StateManager;
import shared.tank.state.StateManager.StateType;
import shared.tank.state.StateManager.WeaponType;
import shared.tank.state.TankState;
import shared.tank.state.WeaponState;

public final class Session implements shared.IObserver {
    public static final int PANEL_W = 800;
    public static final int PANEL_H = 600;

        private static final Pattern ID_PATTERN = Pattern.compile("\\\"id\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
        private static final Pattern TEAM_PATTERN = Pattern.compile("\\\"team\\\"\\s*:\\s*\\\"(blue|red|neutral)\\\"");
        private static final Pattern POSITION_PATTERN = Pattern.compile(
            "\\\"x\\\"\\s*:\\s*(-?\\d+)\\s*,\\s*\\\"y\\\"\\s*:\\s*(-?\\d+)");
        private static final Pattern ARTIFACT_ID_PATTERN = Pattern.compile("\"artifactId\"\\s*:\\s*\"([^\"]+)\"");
        private static final Pattern KIND_PATTERN = Pattern.compile("\"kind\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern TANK_PATTERN = Pattern.compile("\"tank\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern READY_PATTERN = Pattern.compile("\"ready\"\\s*:\\s*(true|false)");
    private static final Pattern ENGINE_PATTERN = Pattern.compile("\"engine\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern TARGET_PATTERN = Pattern.compile("\"target\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern BY_PATTERN = Pattern.compile("\"by\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern BULLET_ID_PATTERN = Pattern.compile("\"bulletId\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern PX_PATTERN = Pattern.compile("\"px\"\\s*:\\s*(-?[0-9.]+)");
    private static final Pattern PY_PATTERN = Pattern.compile("\"py\"\\s*:\\s*(-?[0-9.]+)");
    private static final Pattern ANGLE_PATTERN = Pattern.compile("\"angle\"\\s*:\\s*(-?[0-9.]+)");
    private static final Pattern SPEED_PATTERN = Pattern.compile("\"speed\"\\s*:\\s*(\\d+)");
    private static final Pattern RANGE_PATTERN = Pattern.compile("\"range\"\\s*:\\s*(\\d+)");
    private static final Pattern RADIUS_PATTERN = Pattern.compile("\"radius\"\\s*:\\s*(\\d+)");
    private static final Pattern BLAST_PATTERN = Pattern.compile("\"blast\"\\s*:\\s*(\\d+)");
    private static final Pattern EXPLODE_PATTERN = Pattern.compile("\"explode\"\\s*:\\s*(true|false)");
    private static final Pattern HP_PATTERN = Pattern.compile("\"hp\"\\s*:\\s*(\\d+)");
    private static final Pattern MAX_PATTERN = Pattern.compile("\"max\"\\s*:\\s*(\\d+)");
    private static final long RESPAWN_MILLIS = 5000;
    private static final Pattern STATE_PATTERN = Pattern.compile("\"state\"\\s*:\\s*\"([a-z_]+)\"");
    private static final Pattern LEFT_PATTERN = Pattern.compile("\"left\"\\s*:\\s*(\\d+)");
    private static final Pattern MEDKITS_PATTERN = Pattern.compile("\"medkits\"\\s*:\\s*(\\d+)");
    private static final Pattern HULL_PATTERN = Pattern.compile("\"hull\"\\s*:\\s*(-?[0-9.]+)");
    private static final Pattern TURRET_PATTERN = Pattern.compile("\"turret\"\\s*:\\s*(-?[0-9.]+)");
    private static final double HULL_TURN_PER_TICK = 0.3;   // radians per movement step (~17 degrees)
    private static final long AIM_SEND_MILLIS = 50;          // send aim changes at most 20 times a second
    private static final long COMBAT_LOG_MILLIS = 4000;

    private final static Session instance = new Session();

    private final MapFacade mapFacade = new MapFacade();
    private final MapObjectAbstractFactory factories = new DefaultMapObjectAbstractFactory();
    private final ArtifactFactory artifactFactory = factories.createArtifactFactory();
    private final TankAbstractFactory redTankFactory = new RedTankAbstractFactory();
    private final TankAbstractFactory blueTankFactory = new BlueTankAbstractFactory();
    private final TankAbstractFactory neutralTankFactory = new shared.tank.NeutralTankAbstractFactory();
    private volatile String selectedTankType = "medium";
    private volatile String selectedEngineType = "diesel";
    private volatile Tank currentTank = redTankFactory.createTank("medium");
    private volatile boolean ready;
    private final ArtifactCollection artifacts = new ArtifactCollection();
    private final Set<String> requestedPickups = ConcurrentHashMap.newKeySet();
    private final List<ConnectionObserver> connectionObservers = new CopyOnWriteArrayList<>();
    private String playerId;
    private final Map<String, PlayerState> otherPlayers = new ConcurrentHashMap<>();
    private final Map<String, Tank> otherTanks = new ConcurrentHashMap<>();
    private volatile double myX = 100;
    private volatile double myY = 100;
    private volatile String team;
    private volatile boolean usernameTaken;
    private volatile int redScore;
    private volatile int blueScore;
    public record BaseCaptureState(String team, double progress) {}
    private final Map<String, BaseCaptureState> baseCaptureStates = new ConcurrentHashMap<>();
    public BaseCaptureState getBaseCaptureState(int x, int y) { return baseCaptureStates.get(x + ":" + y); }
    private volatile Consumer<String> chatListener = text -> {};
    private volatile Runnable updateListener = () -> { };

    public record HealthState(int hp, int max) {}
    public record BulletView(double x, double y, int radius, String team) {}
    public record ExplosionView(double x, double y, int radius, double progress) {}
    private record ActiveBullet(double startX, double startY, double cos, double sin, int speed, int range,
                                int radius, String team, long spawnMillis) {}
    private record ActiveEffect(double x, double y, int radius, long startMillis, long durationMillis) {}
    private record LogEntry(String text, long timeMillis) {}
    private final Map<String, ActiveBullet> bullets = new ConcurrentHashMap<>();
    private final List<ActiveEffect> effects = new CopyOnWriteArrayList<>();
    private final Map<String, HealthState> health = new ConcurrentHashMap<>();
    private final Set<String> destroyedPlayers = ConcurrentHashMap.newKeySet();
    private final Set<String> eliminatedPlayers = ConcurrentHashMap.newKeySet();
    private final List<LogEntry> combatLog = new CopyOnWriteArrayList<>();
    private volatile long respawnAtMillis;
    private volatile long lastShotMillis;

    private final Map<String, TankState> tankStates = new ConcurrentHashMap<>();
    private volatile long myStateEndsAt;
    private volatile WeaponState myWeapon = StateManager.create(WeaponType.NORMAL);
    private volatile long myWeaponEndsAt;
    private volatile int medkits;
    private volatile int rewindCharges;
    private volatile long rewindEpoch;
    private static final Pattern REWINDS_PATTERN = Pattern.compile("\"rewinds\"\\s*:\\s*(\\d+)");
    private static final Pattern EPOCH_PATTERN = Pattern.compile("\"epoch\"\\s*:\\s*(\\d+)");

    private volatile double hullAngle;       
    private volatile double turretAngle;
    private volatile double lastSentTurretAngle;
    private volatile long lastAimSendMillis;
    private WebSocketClient wsClient;

    private Session() {
        applyGroundEffects();
    }

    public void setup(String playerId, String serverUri) {
        instance.playerId = playerId;
        rewindEpoch = 0; rewindCharges = 0;
        connect(serverUri);
    }

    public static Session getInstance() {
        return instance;
    }

    public String getPlayerId() {
        return playerId;
    }

    public int getMyX() {
        return (int) Math.round(myX);
    }

    public int getMyY() {
        return (int) Math.round(myY);
    }

    public String getTeam() {
        return team;
    }

    public int getRedScore() { return redScore; }
    public int getBlueScore() { return blueScore; }

    public Tank getCurrentTank() {
        return currentTank;
    }

    public String getSelectedTankType() {
        return selectedTankType;
    }

    /** Returns the abstract factory matching the currently selected team.
     * Before a team is selected, the red factory is used for lobby previews.
     */
    public TankAbstractFactory getTankFactory() {
        return "blue".equals(team) ? blueTankFactory : redTankFactory;
    }

    public Tank createTankForTeam(String playerTeam, String tankType, String engineType) {
        TankAbstractFactory factory = "neutral".equals(playerTeam) ? neutralTankFactory : "blue".equals(playerTeam) ? blueTankFactory : redTankFactory;
        Tank tank = factory.createTank(tankType);
        tank.setEngine(Engine.create(engineType));
        return tank;
    }

    private Tank buildSelectedTank() {
        Tank tank = getTankFactory().createTank(selectedTankType);
        tank.setEngine(Engine.create(selectedEngineType));
        return tank;
    }

    public boolean isReady() {
        return ready;
    }

    public synchronized void setReady(boolean isReady) {
        if (isReady && team == null) {
            return;
        }
        ready = isReady;
        sendPosition();
        updateListener.run();
    }

    public synchronized void changeTank(String tankType) {
        if (!getTankFactory().getTankTypes().contains(tankType)) {
            return;
        }
        selectedTankType = tankType;
        currentTank = buildSelectedTank();
        applyGroundEffects();
        sendPosition();
        checkArtifactPickup();
        updateListener.run();
    }

    public synchronized void changeEngine(String engineType) {
        if (!Engine.TYPES.contains(engineType)) {
            return;
        }
        selectedEngineType = engineType;
        currentTank = buildSelectedTank();
        applyGroundEffects();
        sendPosition();
        updateListener.run();
    }

    public boolean isUsernameTaken() {
        return usernameTaken;
    }

    public void addConnectionObserver(ConnectionObserver observer) {
        if (observer == null) {
            return;
        }
        connectionObservers.add(observer);
        if (usernameTaken) {
            observer.onUsernameTaken();
        }
    }

    public void removeConnectionObserver(ConnectionObserver observer) {
        connectionObservers.remove(observer);
    }

    public boolean isReadyToStart() {
        Map<String, PlayerState> players = getOtherPlayers();
        if (!ready || players.isEmpty()) {
            return false;
        }
        return players.values().stream().allMatch(PlayerState::ready);
    }

    public Map<String, PlayerState> getOtherPlayers() {
        Map<String, PlayerState> humans = new HashMap<>(otherPlayers);
        humans.keySet().removeIf(id -> id.startsWith("npc-"));
        return humans;
    }

    public Map<String, PlayerState> getRemoteTanks() {
        return new HashMap<>(otherPlayers);
    }

    public ArtifactIterator createArtifactIterator() {
        return artifacts.createIterator();
    }

    public List<Artifact> getArtifacts() {
        List<Artifact> result = new ArrayList<>();
        ArtifactIterator artifactIterator = artifacts.createIterator();
        while (artifactIterator.hasNext()) {
            result.add(artifactIterator.next());
        }
        return result;
    }

    /** Shared client-side map state used by both game logic and rendering. */
    public int getMapWidth() { return mapFacade.getWidth(); }
    public int getMapHeight() { return mapFacade.getHeight(); }

    public List<MapObject> getMapObjects() {
        return mapFacade.getObjects();
    }

   
    public void fire(double angle) {
        if (team == null || !ready || !isAlive() || !getMyState().canFire()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastShotMillis < getReloadMillis()) {
            return;
        }
        lastShotMillis = now;
        // Locale.ROOT: always "1.5708", never "1,5708" (Lithuanian Windows uses a comma)
        send(String.format(Locale.ROOT, "{\"type\":\"fire\",\"id\":\"%s\",\"angle\":%.4f}", playerId, angle));
    }

    public double getHullAngle() {
        return hullAngle;
    }

    public double getTurretAngle() {
        return turretAngle;
    }

    public synchronized void setAim(double angle) {
        turretAngle = angle;
        long now = System.currentTimeMillis();
        if (Math.abs(angleDifference(angle, lastSentTurretAngle)) > 0.03 && now - lastAimSendMillis >= AIM_SEND_MILLIS) {
            sendPosition();
        }
    }

    /** 0 = just fired, 1 = ready to fire. */
    public double getReloadProgress() {
        double elapsed = System.currentTimeMillis() - lastShotMillis;
        return Math.min(1.0, elapsed / getReloadMillis());
    }

    private long getReloadMillis() {
        return Math.round(currentTank.getCannon().getReloadMillis() * myWeapon.reloadMultiplier());
    }

    public int getRewindCharges() { return rewindCharges; }

    public void useRewind() {
        if (team != null && ready && isAlive() && rewindCharges > 0) {
            send(String.format("{\"type\":\"useRewind\",\"id\":\"%s\"}", playerId));
        }
    }

    public void useMedkit() {
        if (team != null && ready && medkits > 0) {
            send(String.format("{\"type\":\"useMedkit\",\"id\":\"%s\"}", playerId));
        }
    }

    public TankState getMyState() {
        return getTankState(playerId);
    }

    public TankState getTankState(String id) {
        TankState state = id == null ? null : tankStates.get(id);
        return state == null ? StateManager.create(StateType.ALIVE) : state;
    }

    public int getStateSecondsLeft() {
        return secondsUntil(myStateEndsAt);
    }

    public WeaponState getWeaponState() {
        return myWeapon;
    }

    public int getWeaponSecondsLeft() {
        return secondsUntil(myWeaponEndsAt);
    }

    public int getMedkits() {
        return medkits;
    }

    private static int secondsUntil(long millis) {
        return (int) Math.max(0, Math.ceil((millis - System.currentTimeMillis()) / 1000.0));
    }

    public boolean isAlive() {
        return !destroyedPlayers.contains(playerId) && !eliminatedPlayers.contains(playerId);
    }

    public boolean isEliminated() {
        return eliminatedPlayers.contains(playerId);
    }

    /** True while another player's tank is destroyed (waiting to respawn, or out of the game). */
    public boolean isDestroyed(String id) {
        return destroyedPlayers.contains(id) || eliminatedPlayers.contains(id);
    }

    public int getRespawnSecondsLeft() {
        long left = respawnAtMillis - System.currentTimeMillis();
        return (int) Math.max(0, Math.ceil(left / 1000.0));
    }

    public HealthState getMyHealth() {
        HealthState mine = health.get(playerId == null ? "" : playerId);
        int max = currentTank.getMaxHealth();
        return mine != null ? mine : new HealthState(max, max);
    }

    /** Health of another player, or null before the server has reported it. */
    public HealthState getHealthOf(String id) {
        return health.get(id);
    }

    /** Pellets in flight, at their current position. */
    public List<BulletView> getBullets() {
        long now = System.currentTimeMillis();
        List<BulletView> views = new ArrayList<>();
        for (Map.Entry<String, ActiveBullet> entry : bullets.entrySet()) {
            ActiveBullet b = entry.getValue();
            double travelled = b.speed() * (now - b.spawnMillis()) / 1000.0;
            if (travelled > b.range() + 60) {
                bullets.remove(entry.getKey());   // the server's end message got lost; tidy up
                continue;
            }
            travelled = Math.min(travelled, b.range());
            views.add(new BulletView(b.startX() + b.cos() * travelled, b.startY() + b.sin() * travelled,
                    b.radius(), b.team()));
        }
        return views;
    }

    /** Explosions and hit sparks that are still visible. */
    public List<ExplosionView> getExplosions() {
        long now = System.currentTimeMillis();
        effects.removeIf(e -> now - e.startMillis() > e.durationMillis());
        List<ExplosionView> views = new ArrayList<>();
        for (ActiveEffect e : effects) {
            views.add(new ExplosionView(e.x(), e.y(), e.radius(),
                    (now - e.startMillis()) / (double) e.durationMillis()));
        }
        return views;
    }

    /** Recent kill messages, newest last. */
    public List<String> getCombatLog() {
        long now = System.currentTimeMillis();
        combatLog.removeIf(entry -> now - entry.timeMillis() > COMBAT_LOG_MILLIS);
        return combatLog.stream().map(LogEntry::text).toList();
    }

    /** Cached tank used to draw and collide with another player (avoids building a new tank every frame). */
    public Tank getDisplayTank(PlayerState player) {
        return tankFor(player);
    }

    public synchronized void chooseTeam(String selectedTeam) {
        if (ready || (!"blue".equals(selectedTeam) && !"red".equals(selectedTeam))) {
            return;
        }
        team = selectedTeam;
        // Re-create the selected tank from the team's concrete abstract factory.
        currentTank = buildSelectedTank();
        Point spawn = mapFacade.getSpawnPoint(selectedTeam);
        myX = spawn.x;
        myY = spawn.y;
        hullAngle = "blue".equals(selectedTeam) ? Math.PI : 0;
        turretAngle = hullAngle;
        applyGroundEffects();
        sendTeamSelection();
        sendPosition();
        updateListener.run();
    }

    public void setUpdateListener(Runnable updateListener) {
        this.updateListener = updateListener == null ? () -> { } : updateListener;
    }

    public synchronized void move(boolean up, boolean down, boolean left, boolean right) {
        TankState state = getMyState();
        if (!isAlive() || !state.canMove()) {
            return;   // dead, or standing still while healing
        }
        int horizontalDirection = (right ? 1 : 0) - (left ? 1 : 0);
        int verticalDirection = (down ? 1 : 0) - (up ? 1 : 0);
        if (horizontalDirection == 0 && verticalDirection == 0) {
            return;
        }

        double travelAngle = Math.atan2(verticalDirection, horizontalDirection);
        double turn = angleDifference(travelAngle, hullAngle);
        hullAngle += Math.max(-HULL_TURN_PER_TICK, Math.min(HULL_TURN_PER_TICK, turn));

        int size = currentTank.getSize();
        double step = currentTank.getCurrentSpeed() * state.speedMultiplier();
        double nextX = clamp(myX + horizontalDirection * step, 0, mapFacade.getWidth() - size);
        double nextY = clamp(myY + verticalDirection * step, 0, mapFacade.getHeight() - size);

        if (canMoveTo((int) Math.round(nextX), getMyY())) {
            myX = nextX;
        }
        if (canMoveTo(getMyX(), (int) Math.round(nextY))) {
            myY = nextY;
        }
        applyGroundEffects();
        sendPosition();
        checkArtifactPickup();
        updateListener.run();
    }

    private void checkArtifactPickup() {
        if (team == null || !isAlive() || !getMyState().canPickUp()) {
            return;
        }
        Rectangle playerBounds = new Rectangle(getMyX(), getMyY(), currentTank.getSize(), currentTank.getSize());
        ArtifactIterator artifactIterator = artifacts.createIterator();
        while (artifactIterator.hasNext()) {
            Artifact artifact = artifactIterator.next();
            Rectangle artifactBounds = new Rectangle(
                    artifact.getX(), artifact.getY(), artifact.getWidth(), artifact.getHeight());
            if (playerBounds.intersects(artifactBounds) && requestedPickups.add(artifact.getId())) {
                send(String.format("{\"type\":\"artifactPickup\",\"id\":\"%s\",\"artifactId\":\"%s\"}",
                        playerId, artifact.getId()));
            }
        }
    }

    private boolean canMoveTo(int x, int y) {
        MapObject next = new TankMapObjectAdapter(currentTank, x, y);
        return !mapFacade.collidesWithWall(next) && !collidesWithOtherTank(next);
    }

    private boolean collidesWithOtherTank(MapObject next) {
        MapObject current = new TankMapObjectAdapter(currentTank, getMyX(), getMyY());
        for (Map.Entry<String, PlayerState> entry : otherPlayers.entrySet()) {
            PlayerState player = entry.getValue();
            if (!player.ready() || player.team() == null || isDestroyed(entry.getKey())) {
                continue;
            }
            MapObject other = new TankMapObjectAdapter(tankFor(player), player.x(), player.y());
            if (mapFacade.isBlockedBy(next, other) && !mapFacade.isBlockedBy(current, other)) {
                return true;
            }
        }
        return false;
    }

    private Tank tankFor(PlayerState player) {
        String key = player.team() + ":" + player.tankType() + ":" + player.engineType();
        return otherTanks.computeIfAbsent(key,
                ignored -> createTankForTeam(player.team(), player.tankType(), player.engineType()));
    }

    private void applyGroundEffects() {
        applyTerrain(currentTank, getMyX(), getMyY());
    }

    public void applyTerrain(Tank tank, int x, int y) {
        tank.setTerrainStrategy(mapFacade.getTerrainAt(new TankMapObjectAdapter(tank, x, y)));
    }

    private void connect(String serverUri) {
        try {
            wsClient = new WebSocketClient(new URI(serverUri)) {
                @Override
                public void onOpen(ServerHandshake handshakedata) {
                    System.out.println("[client:" + playerId + "] connected to " + serverUri);
                    connectionObservers.forEach(ConnectionObserver::onConnected);
                    send(String.format("{\"type\":\"join\",\"id\":\"%s\"}", playerId));
                }

                @Override
                public void onMessage(String message) {
                    if (message.contains("\"type\":\"usernameTaken\"")) {
                        usernameTaken = true;
                        connectionObservers.forEach(ConnectionObserver::onUsernameTaken);
                        close();
                        return;
                    }
                    handleIncoming(message);
                }

                @Override
                public void onClose(int code, String reason, boolean remote) {
                    System.out.println("[client:" + playerId + "] disconnected: " + reason);
                    if (!usernameTaken) {
                        connectionObservers.forEach(observer -> observer.onDisconnected(reason));
                    }
                }

                @Override
                public void onError(Exception ex) {
                    System.err.println("[client:" + playerId + "] error: " + ex.getMessage());
                    connectionObservers.forEach(observer -> observer.onError(ex));
                }
            };
            wsClient.connect();
        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    private synchronized void sendPosition() {
        lastSentTurretAngle = turretAngle;
        lastAimSendMillis = System.currentTimeMillis();
        send(String.format(Locale.ROOT, "{\"type\":\"position\",\"id\":\"%s\",\"x\":%d,\"y\":%d,\"team\":\"%s\",\"tank\":\"%s\",\"engine\":\"%s\",\"ready\":%b,\"hull\":%.3f,\"turret\":%.3f,\"epoch\":%d}",
                playerId, getMyX(), getMyY(), team == null ? "" : team, currentTank.getType(),
                currentTank.getEngine().getType(), ready, hullAngle, turretAngle, rewindEpoch));
    }

    private void sendTeamSelection() {
        send(String.format("{\"type\":\"team\",\"id\":\"%s\",\"team\":\"%s\"}", playerId, team));
    }

    private void send(String message) {
        if (wsClient != null && wsClient.isOpen()) {
            wsClient.send(message);
        }
    }

    public void setChatListener(Consumer<String> listener) {
        chatListener = listener == null ? text -> {} : listener;
    }

    public void sendChat(String text) {
        if (text == null || text.isBlank() || text.length() > 256) return;
        send(ChatProtocol.encode("chat",text.strip()));
    }

    private void handleIncoming(String message) {
        if (message.startsWith("{\"type\":\"chatMessage\"")) {
            try { chatListener.accept(ChatProtocol.decode(message,"chatMessage",4096)); }
            catch (IllegalArgumentException ignored) { }
            return;
        }
        if (message.contains("\"type\":\"bulletSpawn\"")) {
            handleBulletSpawn(message);
            return;
        }
        if (message.contains("\"type\":\"bulletEnd\"")) {
            handleBulletEnd(message);
            return;
        }
        if (message.contains("\"type\":\"health\"")) {
            handleHealth(message);
            return;
        }
        if (message.contains("\"type\":\"died\"")) {
            handleDied(message);
            return;
        }
        if (message.startsWith("{\"type\":\"rewind\"")) {
            handleRewind(message);
            return;
        }
        if (message.contains("\"type\":\"respawn\"")) {
            handleRespawn(message);
            return;
        }
        if (message.contains("\"type\":\"tankState\"")) {
            handleTankState(message);
            return;
        }
        if (message.contains("\"type\":\"weaponState\"")) {
            handleWeaponState(message);
            return;
        }
        if (message.contains("\"type\":\"inventory\"")) {
            handleInventory(message);
            return;
        }
        if (message.contains("\"type\":\"baseCaptureProgress\"")) {
            handleCaptureProgress(message);
            return;
        }
        if (message.contains("\"type\":\"baseState\"") || message.contains("\"type\":\"scoreUpdate\"")) {
            handleBaseOrScoreUpdate(message);
            return;
        }
        if (message.contains("\"type\":\"artifactSpawn\"")) {
            handleArtifactSpawn(message);
            return;
        }

        if (message.contains("\"type\":\"artifactRemove\"")) {
            handleArtifactRemove(message);
            return;
        }

        Matcher idMatcher = ID_PATTERN.matcher(message);
        if (!idMatcher.find()) {
            return;
        }
        String id = idMatcher.group(1);
        if (id.equals(playerId)) {
            return;
        }

        if (message.contains("\"type\":\"leave\"")) {
            otherPlayers.remove(id);
            health.remove(id);
            destroyedPlayers.remove(id);
            eliminatedPlayers.remove(id);
            tankStates.remove(id);
            connectionObservers.forEach(observer -> observer.onPlayerDisconnected(id));
        } else {
            PlayerState previous = otherPlayers.get(id);
            Matcher teamMatcher = TEAM_PATTERN.matcher(message);
            Matcher positionMatcher = POSITION_PATTERN.matcher(message);
            Matcher tankMatcher = TANK_PATTERN.matcher(message);
            Matcher readyMatcher = READY_PATTERN.matcher(message);
            Matcher engineMatcher = ENGINE_PATTERN.matcher(message);
            String remoteTeam = teamMatcher.find() ? teamMatcher.group(1) : previous == null ? null : previous.team();
            boolean hasPosition = positionMatcher.find();
            int remoteX = hasPosition ? Integer.parseInt(positionMatcher.group(1)) : previous == null ? 100 : previous.x();
            int remoteY = hasPosition ? Integer.parseInt(positionMatcher.group(2)) : previous == null ? 100 : previous.y();
            String remoteTank = tankMatcher.find() ? tankMatcher.group(1) : previous == null ? "medium" : previous.tankType();
            if (!getTankFactory().getTankTypes().contains(remoteTank)) {
                remoteTank = "medium";
            }
            boolean remoteReady = readyMatcher.find()
                    ? Boolean.parseBoolean(readyMatcher.group(1))
                    : previous != null && previous.ready();
            String remoteEngine = engineMatcher.find() ? engineMatcher.group(1) : previous == null ? "diesel" : previous.engineType();
            if (!Engine.TYPES.contains(remoteEngine)) {
                remoteEngine = "diesel";
            }
            String hull = find(HULL_PATTERN, message);
            String turret = find(TURRET_PATTERN, message);
            double defaultAngle = "blue".equals(remoteTeam) ? Math.PI : 0;
            double remoteHull = hull != null ? Double.parseDouble(hull) : previous == null ? defaultAngle : previous.hullAngle();
            double remoteTurret = turret != null ? Double.parseDouble(turret) : previous == null ? remoteHull : previous.turretAngle();
            otherPlayers.put(id, new PlayerState(remoteX, remoteY, remoteTeam, remoteTank, remoteEngine, remoteReady,
                    remoteHull, remoteTurret));
            if (previous == null && message.contains("\"type\":\"join\"")) {
                connectionObservers.forEach(observer -> observer.onPlayerConnected(id));
            }
        }
        updateListener.run();
    }


    private static final Pattern CAPTURE_TEAM_PATTERN = Pattern.compile("\"team\"\\s*:\\s*\"(red|blue|none)\"");
    private static final Pattern CAPTURE_PROGRESS_PATTERN = Pattern.compile("\"progress\"\\s*:\\s*([0-9.]+)");
    private void handleCaptureProgress(String message) {
        Matcher xm = BASE_X_PATTERN.matcher(message), ym = BASE_Y_PATTERN.matcher(message);
        Matcher tm = CAPTURE_TEAM_PATTERN.matcher(message), pm = CAPTURE_PROGRESS_PATTERN.matcher(message);
        if (xm.find() && ym.find() && tm.find() && pm.find()) {
            String team = tm.group(1);
            double progress = Double.parseDouble(pm.group(1));
            String key = Integer.parseInt(xm.group(1)) + ":" + Integer.parseInt(ym.group(1));
            if ("none".equals(team) || progress <= 0) baseCaptureStates.remove(key);
            else baseCaptureStates.put(key, new BaseCaptureState(team, progress));
            updateListener.run();
        }
    }

    private static final Pattern SCORE_PATTERN = Pattern.compile("\"(redScore|blueScore)\"\\s*:\\s*(\\d+)");
    private static final Pattern BASE_X_PATTERN = Pattern.compile("\"baseX\"\\s*:\\s*(-?\\d+)");
    private static final Pattern BASE_Y_PATTERN = Pattern.compile("\"baseY\"\\s*:\\s*(-?\\d+)");
    private static final Pattern OWNER_PATTERN = Pattern.compile("\"owner\"\\s*:\\s*\"(red|blue|neutral)\"");

    private void handleBaseOrScoreUpdate(String message) {
        Matcher scores = SCORE_PATTERN.matcher(message);
        while (scores.find()) {
            int value = Integer.parseInt(scores.group(2));
            if (scores.group(1).equals("redScore")) redScore = value;
            else blueScore = value;
        }
        if (message.contains("\"type\":\"baseState\"")) {
            Matcher xm = BASE_X_PATTERN.matcher(message);
            Matcher ym = BASE_Y_PATTERN.matcher(message);
            Matcher ownerMatcher = OWNER_PATTERN.matcher(message);
            if (xm.find() && ym.find() && ownerMatcher.find()) {
                int bx = Integer.parseInt(xm.group(1));
                int by = Integer.parseInt(ym.group(1));
                String owner = ownerMatcher.group(1);
                mapFacade.setBaseOwner(bx, by, "neutral".equals(owner) ? null : owner);
            }
        }
        updateListener.run();
    }

    @Override
    public void update(String message) {
        handleIncoming(message);
    }

    private void handleArtifactSpawn(String message) {
        Matcher idMatcher = ARTIFACT_ID_PATTERN.matcher(message);
        Matcher kindMatcher = KIND_PATTERN.matcher(message);
        Matcher positionMatcher = POSITION_PATTERN.matcher(message);
        if (!idMatcher.find() || !kindMatcher.find() || !positionMatcher.find()) {
            return;
        }
        Artifact artifact = artifactFactory.createArtifactAt(
                kindMatcher.group(1),
                idMatcher.group(1),
                Integer.parseInt(positionMatcher.group(1)),
                Integer.parseInt(positionMatcher.group(2)));
        artifacts.add(artifact);
        checkArtifactPickup();
        updateListener.run();
    }

    private void handleArtifactRemove(String message) {
        Matcher idMatcher = ARTIFACT_ID_PATTERN.matcher(message);
        if (!idMatcher.find()) {
            return;
        }
        String artifactId = idMatcher.group(1);
        artifacts.remove(artifactId);
        requestedPickups.remove(artifactId);
        updateListener.run();
    }

    private void handleBulletSpawn(String message) {
        String id = find(BULLET_ID_PATTERN, message);
        String x = find(PX_PATTERN, message), y = find(PY_PATTERN, message), angle = find(ANGLE_PATTERN, message);
        String speed = find(SPEED_PATTERN, message), range = find(RANGE_PATTERN, message);
        String radius = find(RADIUS_PATTERN, message), bulletTeam = find(TEAM_PATTERN, message);
        if (id == null || x == null || y == null || angle == null || speed == null || range == null || radius == null) {
            return;
        }
        double a = Double.parseDouble(angle);
        bullets.put(id, new ActiveBullet(Double.parseDouble(x), Double.parseDouble(y), Math.cos(a), Math.sin(a),
                Integer.parseInt(speed), Integer.parseInt(range), Integer.parseInt(radius), bulletTeam,
                System.currentTimeMillis()));
        updateListener.run();
    }

    private void handleBulletEnd(String message) {
        String id = find(BULLET_ID_PATTERN, message);
        if (id != null) {
            bullets.remove(id);
        }
        String x = find(PX_PATTERN, message), y = find(PY_PATTERN, message);
        if (x != null && y != null) {
            long now = System.currentTimeMillis();
            if ("true".equals(find(EXPLODE_PATTERN, message))) {
                String blast = find(BLAST_PATTERN, message);
                effects.add(new ActiveEffect(Double.parseDouble(x), Double.parseDouble(y),
                        blast == null ? 40 : Integer.parseInt(blast), now, 450));
            } else {
                // small spark where the pellet stopped
                effects.add(new ActiveEffect(Double.parseDouble(x), Double.parseDouble(y), 6, now, 150));
            }
        }
        updateListener.run();
    }

    private void handleHealth(String message) {
        String target = find(TARGET_PATTERN, message), hp = find(HP_PATTERN, message), max = find(MAX_PATTERN, message);
        if (target != null && hp != null && max != null) {
            health.put(target, new HealthState(Integer.parseInt(hp), Integer.parseInt(max)));
            updateListener.run();
        }
    }

    private void handleDied(String message) {
        String target = find(TARGET_PATTERN, message);
        if (target == null) {
            return;
        }
        destroyedPlayers.add(target);
        if (target.equals(playerId)) {
            respawnAtMillis = System.currentTimeMillis() + RESPAWN_MILLIS;
        }
        String by = find(BY_PATTERN, message);
        if (by != null && !by.isEmpty()) {
            log(name(by) + " destroyed " + name(target));
        }
        updateListener.run();
    }

    private synchronized void handleRewind(String message) {
        String target = find(TARGET_PATTERN, message);
        String x = find(PX_PATTERN, message), y = find(PY_PATTERN, message);
        String hp = find(HP_PATTERN, message), max = find(MAX_PATTERN, message);
        String hull = find(HULL_PATTERN, message), turret = find(TURRET_PATTERN, message);
        String epoch = find(EPOCH_PATTERN, message);
        if (target == null || x == null || y == null || hp == null || max == null
                || hull == null || turret == null || epoch == null) return;
        int px = (int) Double.parseDouble(x), py = (int) Double.parseDouble(y);
        double h = Double.parseDouble(hull), t = Double.parseDouble(turret);
        health.put(target, new HealthState(Integer.parseInt(hp), Integer.parseInt(max)));
        if (target.equals(playerId)) {
            long nextEpoch = Long.parseLong(epoch);
            if (nextEpoch <= rewindEpoch) return;
            myX = px; myY = py;
            hullAngle = h; turretAngle = t;
            rewindEpoch = nextEpoch;
            applyGroundEffects();
            sendPosition();
            log("You rewound time!");
        } else {
            PlayerState previous = otherPlayers.get(target);
            if (previous != null) otherPlayers.put(target, new PlayerState(px, py, previous.team(),
                    previous.tankType(), previous.engineType(), previous.ready(), h, t));
        }
        updateListener.run();
    }

    private synchronized void handleRespawn(String message) {
        String target = find(TARGET_PATTERN, message);
        String x = find(PX_PATTERN, message), y = find(PY_PATTERN, message);
        String hp = find(HP_PATTERN, message), max = find(MAX_PATTERN, message);
        if (target == null || x == null || y == null) {
            return;
        }
        int px = (int) Double.parseDouble(x), py = (int) Double.parseDouble(y);
        destroyedPlayers.remove(target);
        if (hp != null && max != null) {
            health.put(target, new HealthState(Integer.parseInt(hp), Integer.parseInt(max)));
        }
        if (target.equals(playerId)) {
            myX = px;
            myY = py;
            respawnAtMillis = 0;
            applyGroundEffects();
            sendPosition();
        } else {
            PlayerState previous = otherPlayers.get(target);
            if (previous != null) {
                otherPlayers.put(target, new PlayerState(px, py, previous.team(), previous.tankType(),
                        previous.engineType(), previous.ready(), previous.hullAngle(), previous.turretAngle()));
            }
        }
        updateListener.run();
    }

    private void handleTankState(String message) {
        String target = find(TARGET_PATTERN, message), stateName = find(STATE_PATTERN, message);
        String left = find(LEFT_PATTERN, message);
        if (target == null || stateName == null) {
            return;
        }
        TankState state = StateManager.stateNamed(stateName);
        tankStates.put(target, state);
        if (target.equals(playerId)) {
            myStateEndsAt = System.currentTimeMillis() + (left == null ? 0 : Long.parseLong(left));
        }
        if (StateType.ELIMINATED.name().equalsIgnoreCase(stateName) && eliminatedPlayers.add(target)) {
            destroyedPlayers.add(target);
            log(name(target) + " is out: no bases left");
        }
        updateListener.run();
    }

    private void handleWeaponState(String message) {
        String target = find(TARGET_PATTERN, message), stateName = find(STATE_PATTERN, message);
        String left = find(LEFT_PATTERN, message);
        if (playerId != null && playerId.equals(target) && stateName != null) {
            myWeapon = StateManager.weaponStateNamed(stateName);
            myWeaponEndsAt = System.currentTimeMillis() + (left == null ? 0 : Long.parseLong(left));
            updateListener.run();
        }
    }

    private void handleInventory(String message) {
        String target = find(TARGET_PATTERN, message), count = find(MEDKITS_PATTERN, message);
        if (playerId != null && playerId.equals(target) && count != null) {
            medkits = Integer.parseInt(count);
            String rewinds = find(REWINDS_PATTERN, message);
            if (rewinds != null) rewindCharges = Integer.parseInt(rewinds);
            updateListener.run();
        }
    }

    private void log(String text) {
        combatLog.add(new LogEntry(text, System.currentTimeMillis()));
    }

    private String name(String id) {
        return id.equals(playerId) ? "You" : id;
    }

    /** Shortest signed turn from 'from' to 'to', between -PI and PI. */
    private static double angleDifference(double to, double from) {
        double difference = (to - from) % (2 * Math.PI);
        if (difference > Math.PI) {
            difference -= 2 * Math.PI;
        } else if (difference < -Math.PI) {
            difference += 2 * Math.PI;
        }
        return difference;
    }

    private static String find(Pattern pattern, String message) {
        Matcher matcher = pattern.matcher(message);
        return matcher.find() ? matcher.group(1) : null;
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public record PlayerState(int x, int y, String team, String tankType, String engineType, boolean ready,
                              double hullAngle, double turretAngle) {
    }
}
