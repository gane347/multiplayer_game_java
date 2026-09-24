package server;

import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;

import java.net.InetSocketAddress;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
 */
public class GameServer extends WebSocketServer {

    private final Set<WebSocket> clients = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Map<WebSocket, String> playerMessages = new ConcurrentHashMap<>();
    private static final Pattern ID_PATTERN = Pattern.compile("\\\"id\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");

    public GameServer(int port) {
        super(new InetSocketAddress(port));
    }

    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        clients.add(conn);
        for (String message : playerMessages.values()) {
            conn.send(message);
        }
        System.out.println("[server] client connected: " + conn.getRemoteSocketAddress());
    }

    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        clients.remove(conn);
        String playerId = extractId(playerMessages.remove(conn));
        if (playerId != null) {
            broadcast(String.format("{\"type\":\"leave\",\"id\":\"%s\"}", playerId), conn);
        }
        System.out.println("[server] client disconnected: " + conn.getRemoteSocketAddress());
    }

    @Override
    public void onMessage(WebSocket conn, String message) {
        if (message.contains("\"type\":\"join\"")
                || message.contains("\"type\":\"team\"")
                || message.contains("\"type\":\"position\"")) {
            playerMessages.put(conn, message);
        }
        broadcast(message, conn);
    }

    private void broadcast(String message, WebSocket sender) {
        for (WebSocket client : clients) {
            if (client != sender && client.isOpen()) {
                client.send(message);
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
        setConnectionLostTimeout(30);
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
