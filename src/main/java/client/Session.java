package client;

import java.awt.Rectangle;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

import shared.artifact.Artifact;
import shared.artifact.ArtifactFactory;
import shared.map.DefaultMapObjectAbstractFactory;
import shared.map.GroundObject;
import shared.map.MapObjectAbstractFactory;
import shared.map.MapObject;
import shared.map.RespawnBeacon;
import shared.map.Wall;
import shared.tank.Tank;
import shared.tank.TankStats;
import shared.tank.TankStatsAdapter;
import shared.tank.TankAbstractFactory;
import shared.tank.RedTankAbstractFactory;
import shared.tank.BlueTankAbstractFactory;

public final class Session implements shared.IObserver {
    public static final int PANEL_W = 800;
    public static final int PANEL_H = 600;

        private static final Pattern ID_PATTERN = Pattern.compile("\\\"id\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
        private static final Pattern TEAM_PATTERN = Pattern.compile("\\\"team\\\"\\s*:\\s*\\\"(blue|red)\\\"");
        private static final Pattern POSITION_PATTERN = Pattern.compile(
            "\\\"x\\\"\\s*:\\s*(-?\\d+)\\s*,\\s*\\\"y\\\"\\s*:\\s*(-?\\d+)");
        private static final Pattern ARTIFACT_ID_PATTERN = Pattern.compile("\"artifactId\"\\s*:\\s*\"([^\"]+)\"");
        private static final Pattern KIND_PATTERN = Pattern.compile("\"kind\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern TANK_PATTERN = Pattern.compile("\"tank\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern READY_PATTERN = Pattern.compile("\"ready\"\\s*:\\s*(true|false)");
    private static final Pattern OPACITY_PATTERN = Pattern.compile("\"opacity\"\\s*:\\s*([0-9.]+)");

    private final static Session instance = new Session();

    private final shared.map.Map map = new shared.map.Map();
    private final MapObjectAbstractFactory factories = new DefaultMapObjectAbstractFactory();
    private final ArtifactFactory artifactFactory = factories.createArtifactFactory();
    private final TankAbstractFactory redTankFactory = new RedTankAbstractFactory();
    private final TankAbstractFactory blueTankFactory = new BlueTankAbstractFactory();
    private volatile String selectedTankType = "medium";
    private volatile Tank currentTank = redTankFactory.createTank("medium");
    private volatile TankStats currentStats = new TankStatsAdapter(currentTank);
    private volatile boolean ready;
    private final Map<String, Artifact> artifacts = new ConcurrentHashMap<>();
    private final Set<String> requestedPickups = ConcurrentHashMap.newKeySet();
    private final List<ConnectionObserver> connectionObservers = new CopyOnWriteArrayList<>();
    private String playerId;
    private final Map<String, PlayerState> otherPlayers = new ConcurrentHashMap<>();
    private volatile double myX = 100;
    private volatile double myY = 100;
    private volatile String team;
    private volatile boolean usernameTaken;
    private volatile Runnable updateListener = () -> { };
    private WebSocketClient wsClient;

    private Session() {
    }

    public void setup(String playerId, String serverUri) {
        instance.playerId = playerId;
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

    public Tank getCurrentTank() {
        return currentTank;
    }

    public TankStats getCurrentStats() {
        return currentStats;
    }

    /** Returns the abstract factory matching the currently selected team.
     * Before a team is selected, the red factory is used for lobby previews.
     */
    public TankAbstractFactory getTankFactory() {
        return "blue".equals(team) ? blueTankFactory : redTankFactory;
    }

    /** Creates a tank for a specific player's team (used to render remote players). */
    public Tank createTankForTeam(String playerTeam, String tankType) {
        TankAbstractFactory factory = "blue".equals(playerTeam) ? blueTankFactory : redTankFactory;
        return factory.createTank(tankType);
    }

    public boolean isReady() {
        return ready;
    }

    public void setReady(boolean isReady) {
        if (isReady && team == null) {
            return;
        }
        ready = isReady;
        sendPosition();
        updateListener.run();
    }

    public void changeTank(String tankType) {
        try {
            selectedTankType = tankType;
            currentTank = getTankFactory().createTank(tankType);
        } catch (IllegalArgumentException exception) {
            return;
        }
        applyGroundEffects();
        sendPosition();
        checkArtifactPickup();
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
        if (!ready || otherPlayers.isEmpty()) {
            return false;
        }
        return otherPlayers.values().stream().allMatch(PlayerState::ready);
    }

    public Map<String, PlayerState> getOtherPlayers() {
        return new HashMap<>(otherPlayers);
    }

    public List<Artifact> getArtifacts() {
        return List.copyOf(artifacts.values());
    }

    public void chooseTeam(String selectedTeam) {
        if (ready || (!"blue".equals(selectedTeam) && !"red".equals(selectedTeam))) {
            return;
        }
        team = selectedTeam;
        // Re-create the selected tank from the team's concrete abstract factory.
        currentTank = getTankFactory().createTank(selectedTankType);
        RespawnBeacon beacon = map.getRespawnBeacon(selectedTeam);
        myX = beacon.getX();
        myY = beacon.getY();
        applyGroundEffects();
        sendTeamSelection();
        sendPosition();
        updateListener.run();
    }

    public void setUpdateListener(Runnable updateListener) {
        this.updateListener = updateListener == null ? () -> { } : updateListener;
    }

    public void move(boolean up, boolean down, boolean left, boolean right) {
        int horizontalDirection = (right ? 1 : 0) - (left ? 1 : 0);
        int verticalDirection = (down ? 1 : 0) - (up ? 1 : 0);
        if (horizontalDirection == 0 && verticalDirection == 0) {
            return;
        }

        int size = currentTank.getSize();
        double step = currentStats.getMovementSpeed();
        double nextX = clamp(myX + horizontalDirection * step, 0, PANEL_W - size);
        double nextY = clamp(myY + verticalDirection * step, 0, PANEL_H - size);

        if (!collidesWithWall((int) Math.round(nextX), getMyY(), size)) {
            myX = nextX;
        }
        if (!collidesWithWall(getMyX(), (int) Math.round(nextY), size)) {
            myY = nextY;
        }
        applyGroundEffects();
        sendPosition();
        checkArtifactPickup();
        updateListener.run();
    }

    private void checkArtifactPickup() {
        if (team == null) {
            return;
        }
        Rectangle playerBounds = new Rectangle(getMyX(), getMyY(), currentTank.getSize(), currentTank.getSize());
        for (Artifact artifact : artifacts.values()) {
            Rectangle artifactBounds = new Rectangle(
                    artifact.getX(), artifact.getY(), artifact.getWidth(), artifact.getHeight());
            if (playerBounds.intersects(artifactBounds) && requestedPickups.add(artifact.getId())) {
                send(String.format("{\"type\":\"artifactPickup\",\"id\":\"%s\",\"artifactId\":\"%s\"}",
                        playerId, artifact.getId()));
            }
        }
    }

    private void applyGroundEffects() {
        TankStats stats = new TankStatsAdapter(currentTank);
        int size = currentTank.getSize();
        Rectangle playerBounds = new Rectangle(getMyX(), getMyY(), size, size);
        for (MapObject object : map.getObjects()) {
            if (object instanceof GroundObject ground) {
                Rectangle groundBounds = new Rectangle(
                        ground.getX(), ground.getY(), ground.getWidth(), ground.getHeight());
                if (playerBounds.intersects(groundBounds)) {
                    ground.setPlayerEffects(stats);
                }
            }
        }
        currentStats = stats;
    }

    private boolean collidesWithWall(int x, int y, int size) {
        Rectangle playerBounds = new Rectangle(x, y, size, size);
        for (MapObject object : map.getObjects()) {
            if (object instanceof Wall wall) {
                Rectangle wallBounds = new Rectangle(
                        wall.getX(), wall.getY(), wall.getWidth(), wall.getHeight());
                if (playerBounds.intersects(wallBounds)) {
                    return true;
                }
            }
        }
        return false;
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

    private void sendPosition() {
        send(String.format("{\"type\":\"position\",\"id\":\"%s\",\"x\":%d,\"y\":%d,\"team\":\"%s\",\"tank\":\"%s\",\"ready\":%b,\"opacity\":%s}",
                playerId, getMyX(), getMyY(), team == null ? "" : team, currentTank.getType(), ready,
                currentStats.getOpacity()));
    }

    private void sendTeamSelection() {
        send(String.format("{\"type\":\"team\",\"id\":\"%s\",\"team\":\"%s\"}", playerId, team));
    }

    private void send(String message) {
        if (wsClient != null && wsClient.isOpen()) {
            wsClient.send(message);
        }
    }

    private void handleIncoming(String message) {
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
            connectionObservers.forEach(observer -> observer.onPlayerDisconnected(id));
        } else {
            PlayerState previous = otherPlayers.get(id);
            Matcher teamMatcher = TEAM_PATTERN.matcher(message);
            Matcher positionMatcher = POSITION_PATTERN.matcher(message);
            Matcher tankMatcher = TANK_PATTERN.matcher(message);
            Matcher readyMatcher = READY_PATTERN.matcher(message);
            Matcher opacityMatcher = OPACITY_PATTERN.matcher(message);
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
            float remoteOpacity = opacityMatcher.find()
                    ? Float.parseFloat(opacityMatcher.group(1))
                    : previous == null ? 1f : previous.opacity();
            otherPlayers.put(id, new PlayerState(remoteX, remoteY, remoteTeam, remoteTank, remoteReady, remoteOpacity));
            if (previous == null && message.contains("\"type\":\"join\"")) {
                connectionObservers.forEach(observer -> observer.onPlayerConnected(id));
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
        artifacts.put(artifact.getId(), artifact);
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

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public record PlayerState(int x, int y, String team, String tankType, boolean ready, float opacity) {
    }
}
