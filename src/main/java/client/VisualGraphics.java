package client;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import shared.Artifact;
import shared.Base;
import shared.MapObjects;
import shared.RespawnBeacon;
import shared.Tank;
import shared.Wall;

public final class VisualGraphics extends JFrame {
    private static final Color BLUE = new Color(55, 125, 235);
    private static final Color DARK_BLUE = new Color(20, 70, 160);
    private static final Color LIGHT_BLUE = new Color(130, 180, 255);
    private static final Color RED = new Color(235, 75, 75);
    private static final Color DARK_RED = new Color(160, 25, 25);
    private static final Color LIGHT_RED = new Color(255, 130, 130);

    private final Session session;
    private final shared.Map map = new shared.Map();
    private final GamePanel panel = new GamePanel();
    private final Set<Integer> pressedKeys = ConcurrentHashMap.newKeySet();
    private final JLabel statusLabel = new JLabel("Choose a team to join the match", SwingConstants.CENTER);
    private final JLabel eventLabel = new JLabel(" ", SwingConstants.CENTER);
    private final JPanel waitingPanel = new JPanel(new BorderLayout(12, 12));
    private final JButton blueButton = new JButton("Join Blue");
    private final JButton redButton = new JButton("Join Red");
    private final AtomicBoolean refreshQueued = new AtomicBoolean();
    private boolean gameStarted;

    public VisualGraphics(Session session) {
        this.session = session;
        setTitle("Tanks prototype - " + session.getPlayerId());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        setLayout(new BorderLayout());
        add(eventLabel, BorderLayout.SOUTH);

        createWaitingPanel();
        waitingPanel.setPreferredSize(new Dimension(Session.PANEL_W, Session.PANEL_H));
        add(waitingPanel, BorderLayout.CENTER);

        panel.setFocusable(true);
        panel.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent event) {
                pressedKeys.add(event.getKeyCode());
                if (event.getKeyCode() == KeyEvent.VK_1) {
                    session.changeTank("light");
                } else if (event.getKeyCode() == KeyEvent.VK_2) {
                    session.changeTank("medium");
                } else if (event.getKeyCode() == KeyEvent.VK_3) {
                    session.changeTank("heavy");
                }
            }

            @Override
            public void keyReleased(KeyEvent event) {
                pressedKeys.remove(event.getKeyCode());
            }
        });
        session.setUpdateListener(this::scheduleRefresh);
        session.addConnectionObserver(new ConnectionObserver() {
            @Override
            public void onConnected() {
                SwingUtilities.invokeLater(() -> statusLabel.setText("Connected to server"));
            }

            @Override
            public void onDisconnected(String reason) {
                SwingUtilities.invokeLater(() -> statusLabel.setText("Disconnected from server"));
            }

            @Override
            public void onError(Exception exception) {
                SwingUtilities.invokeLater(() -> statusLabel.setText("Connection error"));
            }

            @Override
            public void onUsernameTaken() {
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("Username taken. Restart with a different username.");
                    blueButton.setEnabled(false);
                    redButton.setEnabled(false);
                });
            }

            @Override
            public void onPlayerConnected(String playerId) {
                SwingUtilities.invokeLater(() ->
                        eventLabel.setText(playerId + " joined the game"));
            }

            @Override
            public void onPlayerDisconnected(String playerId) {
                SwingUtilities.invokeLater(() ->
                        eventLabel.setText(playerId + " left the game"));
            }
        });

        Timer movementTimer = new Timer(16, event -> {
            if (session.isReadyToStart()) {
                session.move(
                        pressedKeys.contains(KeyEvent.VK_UP) || pressedKeys.contains(KeyEvent.VK_W),
                        pressedKeys.contains(KeyEvent.VK_DOWN) || pressedKeys.contains(KeyEvent.VK_S),
                        pressedKeys.contains(KeyEvent.VK_LEFT) || pressedKeys.contains(KeyEvent.VK_A),
                        pressedKeys.contains(KeyEvent.VK_RIGHT) || pressedKeys.contains(KeyEvent.VK_D));
            }
        });
        movementTimer.start();

        pack();
        setVisible(true);
        refreshView();
    }

    private void createWaitingPanel() {
        JLabel titleLabel = new JLabel("Waiting room", SwingConstants.CENTER);
        titleLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 28));
        waitingPanel.add(titleLabel, BorderLayout.NORTH);
        waitingPanel.add(statusLabel, BorderLayout.CENTER);

        JPanel teamButtons = new JPanel(new GridLayout(1, 2, 12, 12));
        blueButton.setBackground(BLUE);
        blueButton.setForeground(Color.WHITE);
        redButton.setBackground(RED);
        redButton.setForeground(Color.WHITE);
        blueButton.addActionListener(event -> session.chooseTeam("blue"));
        redButton.addActionListener(event -> session.chooseTeam("red"));
        teamButtons.add(blueButton);
        teamButtons.add(redButton);
        waitingPanel.add(teamButtons, BorderLayout.SOUTH);
    }

    private void scheduleRefresh() {
        if (refreshQueued.compareAndSet(false, true)) {
            SwingUtilities.invokeLater(() -> {
                refreshQueued.set(false);
                refreshView();
            });
        }
    }

    private void refreshView() {
        if (session.isUsernameTaken()) {
            statusLabel.setText("Username taken. Restart with a different username.");
            blueButton.setEnabled(false);
            redButton.setEnabled(false);
            return;
        }
        boolean ready = session.isReadyToStart();
        if (ready && !gameStarted) {
            remove(waitingPanel);
            add(panel, BorderLayout.CENTER);
            gameStarted = true;
        } else {
            if (!ready) {
                statusLabel.setText(session.getTeam() == null
                        ? "Choose a team to join the match"
                        : "Team selected: " + session.getTeam() + ". Waiting for the other players...");
                blueButton.setEnabled(session.getTeam() == null);
                redButton.setEnabled(session.getTeam() == null);
            }
        }
        revalidate();
        repaint();
        if (ready && gameStarted && !panel.isFocusOwner()) {
            SwingUtilities.invokeLater(panel::requestFocusInWindow);
        }
    }

    private Color tankColor(String team, String tankType, boolean isLocalPlayer) {
        if ("blue".equals(team)) {
            return switch (tankType) {
                case "light" -> LIGHT_BLUE;
                case "heavy" -> DARK_BLUE;
                default -> BLUE;
            };
        }
        if ("red".equals(team)) {
            return switch (tankType) {
                case "light" -> LIGHT_RED;
                case "heavy" -> DARK_RED;
                default -> RED;
            };
        }
        return Color.GRAY;
    }

    private final class GamePanel extends JPanel {
        GamePanel() {
            setBackground(Color.WHITE);
            setPreferredSize(new Dimension(Session.PANEL_W, Session.PANEL_H));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D graphics2D = (Graphics2D) graphics;
            graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            drawMap(graphics2D);
            drawArtifacts(graphics2D);

            Tank myTank = session.getCurrentTank();
            drawTank(graphics2D, session.getMyX(), session.getMyY(),
                    session.getTeam(), myTank, session.getPlayerId() + " (you)", true);

            for (Map.Entry<String, Session.PlayerState> entry : session.getOtherPlayers().entrySet()) {
                Session.PlayerState player = entry.getValue();
                Tank remoteTank = session.getTankFactory().createTank(player.tankType());
                drawTank(graphics2D, player.x(), player.y(), player.team(),
                        remoteTank, entry.getKey(), false);
            }

            graphics2D.setColor(Color.BLACK);
            graphics2D.drawString("Tank: " + myTank.getType().toUpperCase(), 15, 20);
            graphics2D.drawString("HP: " + myTank.getMaxHealth(), 15, 42);
            graphics2D.drawString("Speed: " + myTank.getMovementSpeed(), 15, 64);
            graphics2D.drawString("1: Light   2: Medium   3: Heavy", 15, 86);
        }

        private void drawTank(Graphics2D graphics2D, int x, int y, String team,
                              Tank tank, String label, boolean local) {
            int size = tank.getSize();
            graphics2D.setColor(tankColor(team, tank.getType(), local));
            graphics2D.fillRect(x, y, size, size);
            graphics2D.setColor(Color.BLACK);
            graphics2D.drawRect(x, y, size, size);
            Font oldFont = graphics2D.getFont();
            Font labelFont = oldFont.deriveFont(Font.PLAIN, 12f);
            graphics2D.setFont(labelFont);
            FontMetrics metrics = graphics2D.getFontMetrics();
            int labelX = x + (size - metrics.stringWidth(label)) / 2;
            graphics2D.setColor(Color.BLACK);
            graphics2D.drawString(label, labelX, y - 22);
            String tankName = tank.getType().toUpperCase();
            int typeX = x + (size - metrics.stringWidth(tankName)) / 2;
            graphics2D.drawString(tankName, typeX, y - 8);
            graphics2D.setFont(oldFont);
        }

        private void drawArtifacts(Graphics2D graphics2D) {
            for (Artifact artifact : session.getArtifacts()) {
                int x = artifact.getX();
                int y = artifact.getY();
                graphics2D.setColor(artifact.getColor());
                graphics2D.fillRoundRect(x, y, artifact.getWidth(), artifact.getHeight(), 6, 6);
                graphics2D.setColor(Color.WHITE);
                graphics2D.drawString(artifact.getType().substring(0, 1).toUpperCase(), x + 6, y + 15);
            }
        }

        private void drawMap(Graphics2D graphics2D) {
            for (MapObjects object : map.getObjects()) {
                graphics2D.setColor(object.getColor());
                if (object instanceof Wall) {
                    graphics2D.fillRect(object.getX(), object.getY(), object.getWidth(), object.getHeight());
                } else if (object instanceof RespawnBeacon) {
                    graphics2D.fillRect(object.getX(), object.getY(), object.getWidth(), object.getHeight());
                    graphics2D.setColor(Color.WHITE);
                    graphics2D.drawRect(object.getX(), object.getY(), object.getWidth(), object.getHeight());
                    graphics2D.drawString("B", object.getX() + object.getWidth() / 2 - 4,
                            object.getY() + object.getHeight() / 2 + 5);
                } else if (object instanceof Base base) {
                    graphics2D.fillRect(object.getX(), object.getY(), object.getWidth(), object.getHeight());
                    graphics2D.setColor(Color.WHITE);
                    graphics2D.drawRect(object.getX(), object.getY(), object.getWidth(), object.getHeight());
                    String baseName = base.getTeam() == null ? "-" : base.getTeam();
                    FontMetrics metrics = graphics2D.getFontMetrics();
                    int textX = object.getX() + (object.getWidth() - metrics.stringWidth(baseName)) / 2;
                    int textY = object.getY() + (object.getHeight() + metrics.getAscent()) / 2 - 2;
                    graphics2D.drawString(baseName, textX, textY);
                }
            }
        }
    }
}
