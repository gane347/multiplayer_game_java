package server;

import java.awt.Rectangle;
import java.net.InetSocketAddress;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;

import shared.artifact.Artifact;
import shared.artifact.ArtifactFactory;
import shared.artifact.DefaultArtifactFactory;
import shared.map.MapObject;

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
public class GameServer extends WebSocketServer {
    private static final int ARTIFACT_SPAWN_SECONDS = 10;
    private static final int MAX_ARTIFACTS = 10;
    private static final int MAP_WIDTH = 800;
    private static final int MAP_HEIGHT = 600;
    private static final int SPAWN_ATTEMPTS = 100;

    private final Set<WebSocket> clients = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Map<WebSocket, String> playerMessages = new ConcurrentHashMap<>();
    private final Map<String, WebSocket> playerConnections = new ConcurrentHashMap<>();
    private static final Pattern ID_PATTERN = Pattern.compile("\\\"id\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
    private static final Pattern ARTIFACT_ID_PATTERN = Pattern.compile("\"artifactId\"\\s*:\\s*\"([^\"]+)\"");

    private final ArtifactFactory artifactFactory = new DefaultArtifactFactory();
    private final shared.map.Map map = new shared.map.Map();
    private final Map<String, Artifact> artifacts = new ConcurrentHashMap<>();
    private final AtomicInteger nextArtifactNumber = new AtomicInteger(1);
    private final Random random = new Random();
    private final ScheduledExecutorService artifactSpawner = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "artifact-spawner");
        thread.setDaemon(true);
        return thread;
    });

    public GameServer(int port) {
        super(new InetSocketAddress(port));
    }

    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        attach(conn);
        for (String message : playerMessages.values()) {
            conn.send(message);
        }
        for (Artifact artifact : artifacts.values()) {
            conn.send(spawnMessage(artifact));
        }
        System.out.println("[server] client connected: " + conn.getRemoteSocketAddress());
    }

    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        detach(conn);
        String playerId = extractId(playerMessages.remove(conn));
        if (playerId != null) {
            playerConnections.remove(playerId, conn);
        }
        if (playerId != null) {
            notify(String.format("{\"type\":\"leave\",\"id\":\"%s\"}", playerId), conn);
        }
        if (clients.isEmpty()) {
            artifacts.clear();
        }
        System.out.println("[server] client disconnected: " + conn.getRemoteSocketAddress());
    }

    @Override
    public void onMessage(WebSocket conn, String message) {
        if (message.contains("\"type\":\"artifactPickup\"")) {
            handleArtifactPickup(message);
            return;
        }
        if (message.contains("\"type\":\"join\"")) {
            String playerId = extractId(message);
            if (playerId == null) {
                return;
            }
            WebSocket existingConnection = playerConnections.putIfAbsent(playerId, conn);
            if (existingConnection != null && existingConnection != conn) {
                conn.send("{\"type\":\"usernameTaken\"}");
                System.out.println("[server] rejected duplicate username: " + playerId);
                return;
            }
            if (playerMessages.putIfAbsent(conn, message) != null) {
                return;
            }
        } else if (message.contains("\"type\":\"team\"")
                || message.contains("\"type\":\"position\"")) {
            playerMessages.put(conn, message);
        }
        notify(message, conn);
    }

    private void attach(WebSocket client) {
        clients.add(client);
    }

    private void detach(WebSocket client) {
        clients.remove(client);
    }

    private void notify(String message, WebSocket sender) {
        for (WebSocket client : clients) {
            if (client != sender && client.isOpen()) {
                client.send(message);
            }
        }
    }

    private void broadcastToAll(String message) {
        notify(message, null);
    }

    private void spawnArtifact() {
        if (clients.isEmpty() || artifacts.size() >= MAX_ARTIFACTS) {
            return;
        }
        Rectangle spot = findFreeSpot();
        if (spot == null) {
            return;
        }
        List<String> types = artifactFactory.getArtifactTypes();
        String type = types.get(random.nextInt(types.size()));
        String id = "a" + nextArtifactNumber.getAndIncrement();

        Artifact artifact = artifactFactory.createArtifactAt(type, id, spot.x, spot.y);
        artifacts.put(id, artifact);
        broadcastToAll(spawnMessage(artifact));
        System.out.println("[server] spawned " + type + " " + id + " at " + spot.x + "," + spot.y);
    }

    private Rectangle findFreeSpot() {
        for (int attempt = 0; attempt < SPAWN_ATTEMPTS; attempt++) {
            Rectangle candidate = new Rectangle(
                    random.nextInt(MAP_WIDTH - Artifact.SIZE),
                    random.nextInt(MAP_HEIGHT - Artifact.SIZE),
                    Artifact.SIZE,
                    Artifact.SIZE);
            if (isFree(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private boolean isFree(Rectangle candidate) {
        for (MapObject object : map.getObjects()) {
            if (candidate.intersects(bounds(object))) {
                return false;
            }
        }
        for (Artifact artifact : artifacts.values()) {
            if (candidate.intersects(bounds(artifact))) {
                return false;
            }
        }
        return true;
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
        Artifact artifact = artifacts.remove(artifactId);
        if (artifact != null) {
            broadcastToAll(String.format("{\"type\":\"artifactRemove\",\"artifactId\":\"%s\",\"by\":\"%s\"}",
                    artifactId, playerId));
            System.out.println("[server] " + playerId + " picked up " + artifact.getType() + " " + artifactId);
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
        setConnectionLostTimeout(30);
        artifactSpawner.scheduleAtFixedRate(() -> {
            try {
                spawnArtifact();
            } catch (RuntimeException exception) {
                System.err.println("[server] artifact spawn failed: " + exception.getMessage());
            }
        }, ARTIFACT_SPAWN_SECONDS, ARTIFACT_SPAWN_SECONDS, TimeUnit.SECONDS);
    }

    public static void main(String[] args) {
        int port = 8887;
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }
        GameServer server = new GameServer(port);
        server.start();
        System.out.println("[server] press Ctrl+C to stop");
    }
}