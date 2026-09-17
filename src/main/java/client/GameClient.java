package client;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.net.URI;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Very small prototype: each running instance is one player.
 * Player's own dot is moved with the arrow keys, position is sent to the
 * server as JSON, and positions received from the server (i.e. from the
 * other player, running on a different computer) are drawn as well.
 *
 * Run two instances (normally on two different machines) pointing at the
 * same server:
 *   java -cp dots-game.jar client.GameClient Player1 ws://SERVER_IP:8887
 *   java -cp dots-game.jar client.GameClient Player2 ws://SERVER_IP:8887
 */
public class GameClient extends JFrame {

    private static final int DOT_RADIUS = 12;
    private static final int MOVE_STEP = 6;
    private static final int PANEL_W = 800;
    private static final int PANEL_H = 600;

    // very small hand-rolled parser for {"id":"...","x":N,"y":N} - avoids
    // pulling in a full JSON library for such a simple message shape.
    private static final Pattern MSG_PATTERN = Pattern.compile(
            "\"id\"\\s*:\\s*\"([^\"]+)\"\\s*,\\s*\"x\"\\s*:\\s*(-?\\d+)\\s*,\\s*\"y\"\\s*:\\s*(-?\\d+)");

    private final String playerId;
    private volatile int myX = 100;
    private volatile int myY = 100;

    // other players currently known, keyed by id -> [x, y]
    private final Map<String, int[]> otherPlayers = new ConcurrentHashMap<>();

    private WebSocketClient wsClient;
    private final GamePanel panel = new GamePanel();

    public GameClient(String playerId, String serverUri) {
        this.playerId = playerId;

        setTitle("Dots prototype - " + playerId);
        setSize(PANEL_W, PANEL_H);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        add(panel);

        panel.setFocusable(true);
        panel.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                handleKey(e.getKeyCode());
            }
        });

        connect(serverUri);

        setVisible(true);
        panel.requestFocusInWindow();
    }

    private void connect(String serverUri) {
        try {
            wsClient = new WebSocketClient(new URI(serverUri)) {
                @Override
                public void onOpen(ServerHandshake handshakedata) {
                    System.out.println("[client:" + playerId + "] connected to " + serverUri);
                    sendPosition();
                }

                @Override
                public void onMessage(String message) {
                    handleIncoming(message);
                }

                @Override
                public void onClose(int code, String reason, boolean remote) {
                    System.out.println("[client:" + playerId + "] disconnected: " + reason);
                }

                @Override
                public void onError(Exception ex) {
                    System.err.println("[client:" + playerId + "] error: " + ex.getMessage());
                }
            };
            wsClient.connect();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void handleKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.VK_UP:    myY -= MOVE_STEP; break;
            case KeyEvent.VK_DOWN:  myY += MOVE_STEP; break;
            case KeyEvent.VK_LEFT:  myX -= MOVE_STEP; break;
            case KeyEvent.VK_RIGHT: myX += MOVE_STEP; break;
            default: return;
        }
        myX = clamp(myX, 0, PANEL_W - DOT_RADIUS * 2);
        myY = clamp(myY, 0, PANEL_H - DOT_RADIUS * 2);
        sendPosition();
        panel.repaint();
    }

    private int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private void sendPosition() {
        if (wsClient != null && wsClient.isOpen()) {
            String json = String.format("{\"id\":\"%s\",\"x\":%d,\"y\":%d}", playerId, myX, myY);
            wsClient.send(json);
        }
    }

    private void handleIncoming(String message) {
        Matcher m = MSG_PATTERN.matcher(message);
        if (m.find()) {
            String id = m.group(1);
            int x = Integer.parseInt(m.group(2));
            int y = Integer.parseInt(m.group(3));
            if (!id.equals(playerId)) {
                otherPlayers.put(id, new int[]{x, y});
                SwingUtilities.invokeLater(panel::repaint);
            }
        }
    }

    private class GamePanel extends JPanel {
        GamePanel() {
            setBackground(Color.WHITE);
            setPreferredSize(new Dimension(PANEL_W, PANEL_H));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // my own dot
            g2.setColor(Color.BLUE);
            g2.fillOval(myX, myY, DOT_RADIUS * 2, DOT_RADIUS * 2);
            g2.setColor(Color.BLACK);
            g2.drawString(playerId + " (you)", myX - 10, myY - 6);

            // every other known player
            for (Map.Entry<String, int[]> e : otherPlayers.entrySet()) {
                int[] pos = e.getValue();
                g2.setColor(Color.RED);
                g2.fillOval(pos[0], pos[1], DOT_RADIUS * 2, DOT_RADIUS * 2);
                g2.setColor(Color.BLACK);
                g2.drawString(e.getKey(), pos[0] - 10, pos[1] - 6);
            }
        }
    }

    public static void main(String[] args) {
        String playerId = args.length > 0 ? args[0] : "Player" + (int) (Math.random() * 1000);
        String serverUri = args.length > 1 ? args[1] : "ws://localhost:8887";
        SwingUtilities.invokeLater(() -> new GameClient(playerId, serverUri));
    }
}
