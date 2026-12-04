package server;

import java.awt.Rectangle;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;

import shared.IObserver;
import shared.artifact.Artifact;
import shared.artifact.ArtifactFactory;
import shared.artifact.DefaultArtifactFactory;
import shared.map.MapObject;
import shared.map.Base;

/**
 * Minimal WebSocket relay server.
 *
 * Every connected client sends its own position as a small JSON message,
 * e.g. {"id":"Player1","x":120,"y":80}
 *
 * The server does not need to understand the message content for this
 * prototype - it simply re-broadcasts whatever it receives from one client
 * to every OTHER connected client. This is enough to keep two (or more)
 * players' dots synchronized across different computers.
 *
 * Artifacts are the exception: the server owns them so every player sees the
 * same ones. Every 10 seconds it creates a random artifact at a random free
 * spot and tells all clients. When a client touches one it asks to pick it up;
 * the first request wins and the server tells everyone to remove it.
 */
public class Server extends WebSocketServer implements ISubject {
    private static final int ARTIFACT_SPAWN_SECONDS = 10;
    private static final int MAX_ARTIFACTS = 10;
    private static final int SPAWN_ATTEMPTS = 10;

    private final Set<IObserver> observers = java.util.Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Map<WebSocket, String> playerMessages = new ConcurrentHashMap<>();
    private final Map<String, WebSocket> playerConnections = new ConcurrentHashMap<>();
    private static final Pattern ID_PATTERN = Pattern.compile("\\\"id\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
    private static final Pattern ARTIFACT_ID_PATTERN = Pattern.compile("\"artifactId\"\\s*:\\s*\"([^\"]+)\"");

    private final ArtifactFactory artifactFactory = new DefaultArtifactFactory();
    private final Map<String, Artifact> artifacts = new ConcurrentHashMap<>();
    private final shared.map.Map gameMap = new shared.map.Map();
    private final Map<String, Integer> teamScores = new ConcurrentHashMap<>();
    private final Combat combat = new Combat(gameMap, message -> notifyAll(message));
    private static final long CAPTURE_DURATION_NANOS = TimeUnit.SECONDS.toNanos(4);
    private final Map<String, CaptureProgress> captureProgress = new ConcurrentHashMap<>();

    private static final class CaptureProgress {
        String team;
        long startedAtNanos;
        CaptureProgress(String team, long startedAtNanos) {
            this.team = team;
            this.startedAtNanos = startedAtNanos;
        }
    }
    private static final Pattern X_PATTERN = Pattern.compile("\"x\"\\s*:\\s*(-?\\d+)");
    private static final Pattern Y_PATTERN = Pattern.compile("\"y\"\\s*:\\s*(-?\\d+)");
    private static final Pattern TEAM_PATTERN = Pattern.compile("\"team\"\s*:\s*\"(red|blue)\"");
    private final Random random = new Random();
    private final ScheduledExecutorService artifactSpawner = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "artifact-spawner");
        thread.setDaemon(true);
        return thread;
    });
    private final ScheduledExecutorService captureTicker = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "base-capture-ticker");
        thread.setDaemon(true);
        return thread;
    });

    public Server(int port) {
        super(new InetSocketAddress(port));
        teamScores.put("red", 0);
        teamScores.put("blue", 0);
    }

    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        System.out.println("[server] client connected: " + conn.getRemoteSocketAddress());
    }

    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        SocketObserver client = findObserver(conn);
        if (client != null) {
            detach(client);
        }
        String playerId = extractId(playerMessages.remove(conn));
        combat.removePlayer(playerId);
        if (playerId != null && playerConnections.remove(playerId, conn)) {
            notifyAllExcept(String.format("{\"type\":\"leave\",\"id\":\"%s\"}", playerId), client);
        }
        if (observers.isEmpty()) {
            artifacts.clear();
        }
        System.out.println("[server] client disconnected: " + conn.getRemoteSocketAddress());
    }

    @Override
    public void onMessage(WebSocket conn, String message) {
        SocketObserver client = findObserver(conn);
        if (client == null) {
            receiveFromClient(new SocketObserver(conn), message);
            return;
        }
        receiveFromClient(client, message);
    }

    @Override
    public void receiveFromClient(IObserver observer, String message) {
        if (!(observer instanceof SocketObserver client)) {
            return;
        }
        WebSocket conn = client.getConnection();
        if (message.contains("\"type\":\"artifactPickup\"")) {
            handleArtifactPickup(message);
            return;
        }
        if (message.contains("\"type\":\"fire\"")) {
            if (observers.contains(client)) {
                combat.onFire(message);
            }
            return;
        }
        if (message.contains("\"type\":\"useMedkit\"")) {
            if (observers.contains(client)) {
                combat.onUseMedkit(message);
            }
            return;
        }
        if (message.contains("\"type\":\"disconnect\"")) {
            disconnect(client);
            return;
        }
        if (message.contains("\"type\":\"join\"")) {
            String playerId = extractId(message);
            if (playerId == null) {
                return;
            }
            synchronized (this) {
                WebSocket existingConnection = playerConnections.putIfAbsent(playerId, conn);
                if (existingConnection != null && existingConnection != conn) {
                    conn.send("{\"type\":\"usernameTaken\"}");
                    System.out.println("[server] rejected duplicate username: " + playerId);
                    return;
                }
                if (playerMessages.putIfAbsent(conn, message) != null) {
                    return;
                }
                attach(client);
                for (Map.Entry<WebSocket, String> entry : playerMessages.entrySet()) {
                    if (entry.getKey() != conn) {
                        client.update(entry.getValue());
                    }
                }
                for (Artifact artifact : artifacts.values()) {
                    client.update(spawnMessage(artifact));
                }
                sendScoreState(client);
                sendBaseStates(client);
                combat.sendStateTo(client::update);
                client.update("{\"type\":\"connectionSuccess\"}");
                notifyAllExcept(String.format("{\"type\":\"join\",\"id\":\"%s\"}", playerId), client);
            }
            return;
        } if (message.contains("\"type\":\"team\"")
                || message.contains("\"type\":\"position\"")) {
            if (!observers.contains(client)) {
                return;
            }
            playerMessages.put(conn, message);
            if (message.contains("\"type\":\"position\"")) {
                combat.onPosition(message);
                // Evaluate immediately for responsive UI; the scheduled ticker below
                // continues capture timing even while every tank is standing still.
                handleBaseCapture(message);
            }
            notifyAllExcept(message, client);
            return;
        }
    }


    private synchronized void handleBaseCapture(String message) {
        Matcher idMatcher = ID_PATTERN.matcher(message);
        if (!idMatcher.find()) return;
        String playerId = idMatcher.group(1);
        long now = System.nanoTime();

        for (MapObject object : gameMap.getObjects()) {
            if (!(object instanceof Base base)) continue;
            Rectangle baseBounds = new Rectangle(base.getX(), base.getY(), base.getWidth(), base.getHeight());
            String key = baseKey(base);
            String occupyingTeam = getSingleOccupyingTeam(baseBounds);

            // Empty or contested bases cannot progress. A contest interrupts the timer.
            if (occupyingTeam == null || occupyingTeam.equals(base.getTeam())) {
                if (captureProgress.remove(key) != null) {
                    broadcastCaptureProgress(base, null, 0.0);
                }
                continue;
            }

            CaptureProgress progress = captureProgress.get(key);
            if (progress == null || !progress.team.equals(occupyingTeam)) {
                progress = new CaptureProgress(occupyingTeam, now);
                captureProgress.put(key, progress);
            }

            double fraction = Math.min(1.0, (double) (now - progress.startedAtNanos) / CAPTURE_DURATION_NANOS);
            broadcastCaptureProgress(base, progress.team, fraction);

            if (fraction >= 1.0) {
                base.setTeam(progress.team);
                teamScores.merge(progress.team, 1, Integer::sum);
                captureProgress.remove(key);
                broadcastCaptureProgress(base, null, 0.0);
                String event = String.format("{\"type\":\"baseState\",\"baseX\":%d,\"baseY\":%d,\"owner\":\"%s\",\"redScore\":%d,\"blueScore\":%d,\"by\":\"%s\"}",
                        base.getX(), base.getY(), progress.team, teamScores.get("red"), teamScores.get("blue"), playerId);
                notifyAll(event);
                System.out.println("[server] " + playerId + " captured base at " + base.getX() + "," + base.getY() + " for " + progress.team);
            }
        }
    }

    private String baseKey(Base base) {
        return base.getX() + ":" + base.getY();
    }

    private void broadcastCaptureProgress(Base base, String team, double progress) {
        String message = String.format(java.util.Locale.ROOT,
                "{\"type\":\"baseCaptureProgress\",\"baseX\":%d,\"baseY\":%d,\"team\":\"%s\",\"progress\":%.4f}",
                base.getX(), base.getY(), team == null ? "none" : team, progress);
        notifyAll(message);
    }

    /**
     * Returns "red" or "blue" only when one team exclusively occupies the
     * base territory. Returns null if the base is empty or contested.
     */
    private String getSingleOccupyingTeam(Rectangle baseBounds) {
        String occupyingTeam = null;
        boolean foundTank = false;

        for (String playerMessage : playerMessages.values()) {
            if (playerMessage == null || !playerMessage.contains("\"type\":\"position\"")) continue;
            if (!combat.canCapture(extractId(playerMessage))) continue; // the tank state decides (dead/camouflaged can't capture)

            Matcher xMatcher = X_PATTERN.matcher(playerMessage);
            Matcher yMatcher = Y_PATTERN.matcher(playerMessage);
            Matcher teamMatcher = TEAM_PATTERN.matcher(playerMessage);
            if (!xMatcher.find() || !yMatcher.find() || !teamMatcher.find()) continue;

            int x = Integer.parseInt(xMatcher.group(1));
            int y = Integer.parseInt(yMatcher.group(1));
            String team = teamMatcher.group(1);
            Rectangle tankBounds = new Rectangle(x, y, 30, 30);
            if (!tankBounds.intersects(baseBounds)) continue;

            foundTank = true;
            if (occupyingTeam == null) {
                occupyingTeam = team;
            } else if (!occupyingTeam.equals(team)) {
                return null; // Both teams are present: the base is contested.
            }
        }
        return foundTank ? occupyingTeam : null;
    }

    private void sendScoreState(SocketObserver client) {
        client.update(String.format("{\"type\":\"scoreUpdate\",\"redScore\":%d,\"blueScore\":%d}",
                teamScores.get("red"), teamScores.get("blue")));
    }

    private void sendBaseStates(SocketObserver client) {
        for (MapObject object : gameMap.getObjects()) {
            if (object instanceof Base base) {
                String owner = base.getTeam() == null ? "neutral" : base.getTeam();
                client.update(String.format("{\"type\":\"baseState\",\"baseX\":%d,\"baseY\":%d,\"owner\":\"%s\",\"redScore\":%d,\"blueScore\":%d}",
                        base.getX(), base.getY(), owner, teamScores.get("red"), teamScores.get("blue")));
            }
        }
    }

    @Override
    public void attach(IObserver observer) {
        observers.add(observer);
    }

    @Override
    public void detach(IObserver observer) {
        observers.remove(observer);
    }

    @Override
    public void notifyAll(String message) {
        for (IObserver observer : observers) {
            observer.update(message);
        }
    }

    private void notifyAllExcept(String message, IObserver excluded) {
        for (IObserver observer : observers) {
            if (observer != excluded) {
                observer.update(message);
            }
        }
    }

    private void disconnect(SocketObserver client) {
        WebSocket connection = client.getConnection();
        String playerId = extractId(playerMessages.get(connection));
        if (playerId == null || !playerConnections.remove(playerId, connection)) {
            return;
        }
        playerMessages.remove(connection);
        combat.removePlayer(playerId);
        detach(client);
        if (connection.isOpen()) {
            client.update("{\"type\":\"disconnectionSuccess\"}");
        }
        notifyAll(String.format("{\"type\":\"leave\",\"id\":\"%s\"}", playerId));
        if (observers.isEmpty()) {
            artifacts.clear();
        }
        connection.close();
    }

    private SocketObserver findObserver(WebSocket connection) {
        for (IObserver observer : observers) {
            if (observer instanceof SocketObserver socketObserver
                    && socketObserver.getConnection() == connection) {
                return socketObserver;
            }
        }
        return null;
    }

    private static final class SocketObserver implements IObserver {
        private final WebSocket connection;

        private SocketObserver(WebSocket connection) {
            this.connection = connection;
        }

        private WebSocket getConnection() {
            return connection;
        }

        @Override
        public void update(String message) {
            if (connection.isOpen()) {
                connection.send(message);
            }
        }
    }

    private void spawnArtifact() {
        if (observers.isEmpty() || artifacts.size() >= MAX_ARTIFACTS) {
            return;
        }
        List<String> types = artifactFactory.getArtifactTypes();
        String type = types.get(random.nextInt(types.size()));

        for (int attempt = 0; attempt < SPAWN_ATTEMPTS; attempt++) {
            Artifact artifact = artifactFactory.createArtifact(type);
            if (!overlapsAnotherArtifact(artifact)) {
                artifacts.put(artifact.getId(), artifact);
                notifyAll(spawnMessage(artifact));
                System.out.println("[server] spawned " + type + " " + artifact.getId()
                        + " at " + artifact.getX() + "," + artifact.getY());
                return;
            }
        }
    }

    private boolean overlapsAnotherArtifact(Artifact candidate) {
        for (Artifact artifact : artifacts.values()) {
            if (bounds(candidate).intersects(bounds(artifact))) {
                return true;
            }
        }
        return false;
    }

    private Rectangle bounds(MapObject object) {
        return new Rectangle(object.getX(), object.getY(), object.getWidth(), object.getHeight());
    }

    private void handleArtifactPickup(String message) {
        Matcher matcher = ARTIFACT_ID_PATTERN.matcher(message);
        if (!matcher.find()) {
            return;
        }
        String artifactId = matcher.group(1);
        String playerId = extractId(message);
        if (!combat.canPickUp(playerId)) {
            return;   // dead or healing: the artifact stays on the map
        }
        Artifact artifact = artifacts.remove(artifactId);
        if (artifact != null) {
            notifyAll(String.format("{\"type\":\"artifactRemove\",\"artifactId\":\"%s\",\"by\":\"%s\"}",
                    artifactId, playerId));
            System.out.println("[server] " + playerId + " picked up " + artifact.getType() + " " + artifactId);
            combat.onArtifactPicked(playerId, artifact);
        }
    }

    private String spawnMessage(Artifact artifact) {
        return String.format("{\"type\":\"artifactSpawn\",\"artifactId\":\"%s\",\"kind\":\"%s\",\"x\":%d,\"y\":%d}",
                artifact.getId(), artifact.getType(), artifact.getX(), artifact.getY());
    }

    private String extractId(String message) {
        if (message == null) {
            return null;
        }
        Matcher matcher = ID_PATTERN.matcher(message);
        return matcher.find() ? matcher.group(1) : null;
    }

    @Override
    public void onError(WebSocket conn, Exception ex) {
        System.err.println("[server] error: " + ex.getMessage());
    }

    @Override
    public void onStart() {
        System.out.println("[server] started, listening on port " + getPort());
        combat.start();
        setConnectionLostTimeout(30);
        artifactSpawner.scheduleAtFixedRate(() -> {
            try {
                spawnArtifact();
            } catch (RuntimeException exception) {
                System.err.println("[server] artifact spawn failed: " + exception.getMessage());
            }
        }, ARTIFACT_SPAWN_SECONDS, ARTIFACT_SPAWN_SECONDS, TimeUnit.SECONDS);
        captureTicker.scheduleAtFixedRate(() -> {
            try {
                // Any current position message identifies a connected player. Capture
                // evaluation itself examines all connected players' latest positions.
                String currentPosition = playerMessages.values().stream()
                        .filter(value -> value != null && value.contains("\"type\":\"position\""))
                        .findFirst().orElse(null);
                if (currentPosition != null) {
                    handleBaseCapture(currentPosition);
                }
            } catch (RuntimeException exception) {
                System.err.println("[server] base capture update failed: " + exception.getMessage());
            }
        }, 100, 100, TimeUnit.MILLISECONDS);
    }

    public static void main(String[] args) {
        int port = 8887;
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }
        Server server = new Server(port);
        server.start();
        System.out.println("[server] press Ctrl+C to stop");
    }
}
