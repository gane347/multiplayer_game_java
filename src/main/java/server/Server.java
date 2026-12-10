package server;

import java.net.InetSocketAddress;
import java.util.Map;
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
import shared.chat.ChatProtocol;
/**
 * WebSocket transport and connection management for the multiplayer game.
 * GameMediator coordinates gameplay state and broadcasts resulting events.
 */
public class Server extends WebSocketServer implements ISubject {
    private static final int ARTIFACT_SPAWN_SECONDS = 10;
    private static final int SPAWN_ATTEMPTS = 10;

    private final Set<IObserver> observers = java.util.Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Map<WebSocket, String> playerMessages = new ConcurrentHashMap<>();
    private final Map<WebSocket, Long> lastChat = new ConcurrentHashMap<>();
    private final Map<String, WebSocket> playerConnections = new ConcurrentHashMap<>();
    private static final Pattern ID_PATTERN = Pattern.compile("\\\"id\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
    private final GameMediator gameMediator = new GameMediator(this::notifyAll);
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
    }

    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        System.out.println("[server] client connected: " + conn.getRemoteSocketAddress());
    }

    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        lastChat.remove(conn);
        SocketObserver client = findObserver(conn);
        if (client != null) {
            detach(client);
        }
        String playerId = extractId(playerMessages.remove(conn));
        gameMediator.onPlayerDisconnected(playerId);
        if (playerId != null && playerConnections.remove(playerId, conn)) {
            notifyAllExcept(String.format("{\"type\":\"leave\",\"id\":\"%s\"}", playerId), client);
        }
        if (observers.isEmpty()) {
            gameMediator.clearArtifacts();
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
        // Strict chat packet parsing comes before legacy packet dispatch.
        if (message.startsWith("{\"type\":\"chat\"")) {
            handleChat(client, message);
            return;
        }
        String id = extractId(message);
        // Bind gameplay messages to the connection's registered identity.
        if (!message.startsWith("{\"type\":\"join\"") &&
                (id == null || !id.equals(extractId(playerMessages.get(conn))))) return;
        // NPC identifiers are server-owned and cannot be supplied by a client.
        if (id != null && id.startsWith("npc-")) {
            if (message.startsWith("{\"type\":\"join\"")) conn.send("{\"type\":\"usernameTaken\"}");
            return;
        }
        if (message.startsWith("{\"type\":\"artifactPickup\"")) {
            gameMediator.handleArtifactPickup(message);
            return;
        }
        if (message.startsWith("{\"type\":\"fire\"")) {
            if (observers.contains(client)) {
                gameMediator.onFire(message);
            }
            return;
        }
        if (message.startsWith("{\"type\":\"useRewind\"")) {
            if (observers.contains(client) && !gameMediator.onUseRewind(message)) {
                client.update(ChatProtocol.encode("chatMessage",
                        "[Rewind] Not available: need a charge, five seconds of history, a movable tank and a free destination."));
            }
            return;
        }
        if (message.startsWith("{\"type\":\"useMedkit\"")) {
            if (observers.contains(client)) {
                gameMediator.onUseMedkit(message);
            }
            return;
        }
        if (message.startsWith("{\"type\":\"disconnect\"")) {
            disconnect(client);
            return;
        }
        if (message.startsWith("{\"type\":\"join\"")) {
            String playerId = extractId(message);
            if (playerId == null || playerId.isBlank() || playerId.length()>80
                    || playerId.indexOf('\\')>=0 || playerId.codePoints().anyMatch(Character::isISOControl)) return;
            synchronized (this) {
                if (playerMessages.containsKey(conn)) return;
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
                gameMediator.sendStateTo(client::update);
                client.update("{\"type\":\"connectionSuccess\"}");
                notifyAllExcept(String.format("{\"type\":\"join\",\"id\":\"%s\"}", playerId), client);
            }
            return;
        } if (message.startsWith("{\"type\":\"team\"")
                || message.startsWith("{\"type\":\"position\"")) {
            if (!observers.contains(client)) {
                return;
            }
            if (!gameMediator.isTeamAllowed(id,message)) return;
            if (message.startsWith("{\"type\":\"position\"")) {
                // Commit and relay only accepted positions, within Combat's lock.
                gameMediator.onPosition(message, () -> {
                    playerMessages.put(conn, message);
                    notifyAllExcept(message, client);
                });
            } else {
                playerMessages.put(conn, message);
                notifyAllExcept(message, client);
            }
            return;
        }
    }


    private void handleChat(SocketObserver client, String message) {
        WebSocket connection = client.getConnection();
        String id = extractId(playerMessages.get(connection));
        if (id == null || playerConnections.get(id) != connection || !observers.contains(client)) return;
        long now = System.nanoTime();
        Long previous = lastChat.get(connection);
        if (previous != null && now - previous < TimeUnit.MILLISECONDS.toNanos(200)) return;
        lastChat.put(connection,now);
        try {
            String text = ChatProtocol.decode(message,"chat",256).strip();
            // Chat messages are single-line, bounded text; no packet injection.
            if (text.codePoints().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("Invalid control character");
            if (text.startsWith("/")) {
                String result = gameMediator.onNpcCommand(id,text);
                client.update(ChatProtocol.encode("chatMessage","[NPC] " + result));
            } else {
                notifyAll(ChatProtocol.encode("chatMessage",id + ": " + text));
            }
        } catch (IllegalArgumentException ex) {
            client.update(ChatProtocol.encode("chatMessage","[Chat] " + ex.getMessage()));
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
        gameMediator.onPlayerDisconnected(playerId);
        detach(client);
        if (connection.isOpen()) {
            client.update("{\"type\":\"disconnectionSuccess\"}");
        }
        notifyAll(String.format("{\"type\":\"leave\",\"id\":\"%s\"}", playerId));
        if (observers.isEmpty()) {
            gameMediator.clearArtifacts();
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
        gameMediator.start();
        setConnectionLostTimeout(30);
        artifactSpawner.scheduleAtFixedRate(() -> {
            try {
                if (!observers.isEmpty()) {
                    gameMediator.spawnArtifact();
                }
            } catch (RuntimeException exception) {
                System.err.println("[server] artifact spawn failed: " + exception.getMessage());
            }
        }, ARTIFACT_SPAWN_SECONDS, ARTIFACT_SPAWN_SECONDS, TimeUnit.SECONDS);
        captureTicker.scheduleAtFixedRate(() -> {
            try {
                gameMediator.updateBaseCapture();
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
