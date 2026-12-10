package client;

import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JDialog;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import shared.artifact.Artifact;
import shared.map.Base;
import shared.map.GameMapFactory;
import client.terrain.GroundTexture;
import shared.map.GroundObject;
import shared.map.MapObject;
import shared.map.RespawnBeacon;
import shared.map.Wall;
import shared.tank.Engine;
import shared.tank.Tank;
import shared.tank.state.HealingState;
import shared.tank.state.RapidFireState;
import shared.tank.state.TankState;

import client.decorators.BasicBaseDisplay;
import client.decorators.BaseGroundColorDecorator;
import client.decorators.BaseOwnershipDecorator;
import client.decorators.BaseCaptureProgressDecorator;
import client.decorators.TankDisplayComponent;
import client.decorators.BaseDisplayComponent;
import client.decorators.ScoreboardComponent;
import client.decorators.SelectedTankDecorator;
import client.decorators.PlayerNameDecorator;
import client.decorators.BasicTankDisplay;
import client.decorators.BlueScoreDecorator;
import client.decorators.RedScoreDecorator;
import client.decorators.BasicScoreboardDisplay;
import client.commands.FireCommand;
import client.flyweight.TankSkinFactory;
import client.commands.MoveTankCommand;
import client.commands.ChangeTankCommand;
import client.commands.UndoableCommand;


public final class VisualGraphics extends JFrame {
    private static final Color BLUE = new Color(55, 125, 235);
    private static final Color DARK_BLUE = new Color(20, 70, 160);
    private static final Color LIGHT_BLUE = new Color(130, 180, 255);
    private static final Color RED = new Color(235, 75, 75);
    private static final Color DARK_RED = new Color(160, 25, 25);
    private static final Color LIGHT_RED = new Color(255, 130, 130);

    private final Session session;
    private final GamePanel panel = new GamePanel();
    private final Set<Integer> pressedKeys = ConcurrentHashMap.newKeySet();
    private final Deque<UndoableCommand> tankCommandHistory = new ArrayDeque<>();
    private final JLabel statusLabel = new JLabel("Choose a team to join the match", SwingConstants.CENTER);
    private final JLabel eventLabel = new JLabel(" ", SwingConstants.CENTER);
    private final JPanel waitingPanel = new JPanel(new BorderLayout(12, 12));
    private final JButton blueButton = new JButton("Join Blue");
    private final JButton redButton = new JButton("Join Red");
    private final Map<String, JToggleButton> tankButtons = new LinkedHashMap<>();
    private final Map<String, JToggleButton> engineButtons = new LinkedHashMap<>();
    private final JToggleButton readyButton = new JToggleButton("Ready");
    private final AtomicBoolean refreshQueued = new AtomicBoolean();
    private boolean gameStarted;
    private JDialog chatDialog;
    private final JTextArea chatHistory = new JTextArea(15, 54);
    private final JTextField chatInput = new JTextField();
    private final JLabel chatNotice = new JLabel("T: open chat / NPC commands", SwingConstants.CENTER);
    private long lastMovementNanos = System.nanoTime();
    private long movementAccumulator;
    private static final long MOVEMENT_TICK_NANOS = 16_000_000L;
    private volatile Point aimPoint;          // mouse position on the battlefield
    private volatile boolean triggerHeld;     // left mouse button is down
    private final GroundTexture groundTexture = new GroundTexture(GameMapFactory.getMapName());
    private final TankSkinFactory tankSkins = new TankSkinFactory();
    private final TankDisplayComponent tankDisplay = new SelectedTankDecorator(
            new PlayerNameDecorator(new BasicTankDisplay()));
    private final BaseDisplayComponent baseDisplay = new BaseCaptureProgressDecorator(
            new BaseOwnershipDecorator(
                    new BaseGroundColorDecorator(new BasicBaseDisplay())));
    private final ScoreboardComponent scoreboard = new BlueScoreDecorator(
            new RedScoreDecorator(new BasicScoreboardDisplay()));

    public VisualGraphics(Session session) {
        this.session = session;
        setTitle("Tanks prototype - " + session.getPlayerId());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        setLayout(new BorderLayout());
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(eventLabel, BorderLayout.CENTER);
        JButton chatButton = new JButton("Chat (T)");
        chatButton.addActionListener(event -> openChat());
        footer.add(chatButton, BorderLayout.EAST);
        footer.add(chatNotice, BorderLayout.WEST);
        add(footer, BorderLayout.SOUTH);
        chatHistory.setEditable(false);
        chatHistory.setLineWrap(true);
        chatHistory.setWrapStyleWord(true);
        session.setChatListener(text -> SwingUtilities.invokeLater(() -> {
            appendChat(text);
            if (chatDialog == null || !chatDialog.isVisible()) chatNotice.setText("New chat — press T");
        }));

        createWaitingPanel();
        waitingPanel.setPreferredSize(new Dimension(Session.PANEL_W, Session.PANEL_H));
        add(waitingPanel, BorderLayout.CENTER);

        panel.setFocusable(true);
        panel.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent event) {
                pressedKeys.add(event.getKeyCode());
            }

            @Override
            public void keyReleased(KeyEvent event) {
                pressedKeys.remove(event.getKeyCode());
            }
        });
        panel.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusLost(java.awt.event.FocusEvent event) {
                pressedKeys.clear();
                triggerHeld = false;
            }
        });
        bindGameKey("open-chat", KeyEvent.VK_T, this::openChat);
        tankSkins.getSkin("red");
        tankSkins.getSkin("blue");

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                if (!chatOpen() && SwingUtilities.isLeftMouseButton(event)) {
                    aimPoint = event.getPoint();
                    triggerHeld = true;
                    panel.requestFocusInWindow();
                }
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event)) {
                    triggerHeld = false;
                }
            }

            @Override
            public void mouseMoved(MouseEvent event) {
                aimPoint = event.getPoint();
            }

            @Override
            public void mouseDragged(MouseEvent event) {
                aimPoint = event.getPoint();
            }
        };
        panel.addMouseListener(mouse);
        panel.addMouseMotionListener(mouse);
        // Key bindings work even when Swing focus is on a child component,
        // unlike handling tank selection only through the panel's KeyListener.
        bindGameKey("select-light-tank", KeyEvent.VK_1, () -> executeTankChange("light"));
        bindGameKey("select-medium-tank", KeyEvent.VK_2, () -> executeTankChange("medium"));
        bindGameKey("select-heavy-tank", KeyEvent.VK_3, () -> executeTankChange("heavy"));
        bindGameKey("undo-tank-change", KeyEvent.VK_Z, this::undoLastTankChange);
        bindGameKey("use-rewind", KeyEvent.VK_R, () -> { if (gameStarted) session.useRewind(); });
        bindGameKey("use-medkit", KeyEvent.VK_E, () -> {
            if (gameStarted) {
                session.useMedkit();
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
                    setLobbyButtonsEnabled(false);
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
            long now = System.nanoTime();
            long elapsed = now - lastMovementNanos;
            lastMovementNanos = now;
            if (gameStarted && !chatOpen()) {
                movementAccumulator = Math.min(5 * MOVEMENT_TICK_NANOS,
                        movementAccumulator + Math.max(0, elapsed));
                while (movementAccumulator >= MOVEMENT_TICK_NANOS) {
                    movementAccumulator -= MOVEMENT_TICK_NANOS;
                    new MoveTankCommand(
                            session,
                            pressedKeys.contains(KeyEvent.VK_UP) || pressedKeys.contains(KeyEvent.VK_W),
                            pressedKeys.contains(KeyEvent.VK_DOWN) || pressedKeys.contains(KeyEvent.VK_S),
                            pressedKeys.contains(KeyEvent.VK_LEFT) || pressedKeys.contains(KeyEvent.VK_A),
                            pressedKeys.contains(KeyEvent.VK_RIGHT) || pressedKeys.contains(KeyEvent.VK_D)
                    ).execute();
                }
                // Holding the left mouse button keeps firing; the reload time limits the rate.
                Point aim = aimPoint;
                if (aim != null) {
                    session.setAim(aimAngle(aim));
                }
                if (triggerHeld && aim != null) {
                    new FireCommand(session, aimAngle(aim)).execute();
                }
                panel.repaint();   // pellets and explosions move every frame
            } else {
                movementAccumulator = 0;
                if (gameStarted) panel.repaint(); // multiplayer continues while typing
            }
        });
        movementTimer.start();

        pack();
        setVisible(true);
        refreshView();
    }

    private boolean chatOpen() { return chatDialog != null && chatDialog.isVisible(); }

    private void openChat() {
        pressedKeys.clear();
        triggerHeld = false;
        if (chatDialog == null) {
            chatDialog = new JDialog(this, "Chat and NPC orders", false);
            chatDialog.setDefaultCloseOperation(JDialog.HIDE_ON_CLOSE);
            JPanel content = new JPanel(new BorderLayout(8,8));
            content.setBorder(BorderFactory.createEmptyBorder(10,10,10,10));
            content.add(new JLabel("Chat with players, or type /npc help or /npc list"),BorderLayout.NORTH);
            content.add(new JScrollPane(chatHistory),BorderLayout.CENTER);
            JPanel compose = new JPanel(new BorderLayout(6,0));
            JButton sendButton = new JButton("Send");
            compose.add(chatInput,BorderLayout.CENTER);
            compose.add(sendButton,BorderLayout.EAST);
            content.add(compose,BorderLayout.SOUTH);
            sendButton.addActionListener(e -> submitChat());
            chatInput.addActionListener(e -> submitChat());
            chatDialog.setContentPane(content);
            chatDialog.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0),"close-chat");
            chatDialog.getRootPane().getActionMap().put("close-chat",new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) { chatDialog.setVisible(false); panel.requestFocusInWindow(); }
            });
            chatDialog.addComponentListener(new java.awt.event.ComponentAdapter() {
                @Override public void componentHidden(java.awt.event.ComponentEvent e) {
                    SwingUtilities.invokeLater(panel::requestFocusInWindow);
                }
            });
            appendChat("System: use /npc help for commands. Commands and their responses are private.");
            chatDialog.pack();
            chatDialog.setLocationRelativeTo(this);
        }
        chatDialog.setVisible(true);
        chatDialog.toFront();
        chatInput.requestFocusInWindow();
        chatNotice.setText("T: open chat / NPC commands");
    }

    private void appendChat(String text) {
        chatHistory.append(text + "\n");
        int overflow = chatHistory.getDocument().getLength() - 16000;
        if (overflow > 0) {
            try { chatHistory.getDocument().remove(0,overflow); }
            catch (javax.swing.text.BadLocationException ignored) {}
        }
        chatHistory.setCaretPosition(chatHistory.getDocument().getLength());
    }

    private void submitChat() {
        String text = chatInput.getText().strip();
        if (text.isEmpty()) return;
        if (text.length() > 256) { appendChat("System: maximum 256 characters."); return; }
        if (text.startsWith("/")) appendChat("> " + text);
        session.sendChat(text);
        chatInput.setText("");
        chatInput.requestFocusInWindow();
    }

    private void executeTankChange(String tankType) {
        if (!gameStarted) {
            return;
        }
        ChangeTankCommand command = new ChangeTankCommand(session, tankType);
        command.execute();
        // Only retain commands that actually changed the selected tank.
        if (tankType.equals(session.getSelectedTankType()) && !tankType.equals(commandPreviousType(command))) {
            tankCommandHistory.push(command);
        }
    }

    private String commandPreviousType(ChangeTankCommand command) {
        return command.getPreviousTankType();
    }

   
    private double aimAngle(Point aim) {
        double half = session.getCurrentTank().getSize() / 2.0;
        return Math.atan2(aim.y + cameraY() - (session.getMyY() + half),
                aim.x + cameraX() - (session.getMyX() + half));
    }

    private int cameraX() {
        return cameraOffset(session.getMyX(), session.getCurrentTank().getSize(), panel.getWidth(), session.getMapWidth());
    }

    private int cameraY() {
        return cameraOffset(session.getMyY(), session.getCurrentTank().getSize(), panel.getHeight(), session.getMapHeight());
    }

    static int cameraOffset(int position, int tankSize, int viewport, int world) {
        return Math.max(0, Math.min(Math.max(0, world - viewport), position + tankSize / 2 - viewport / 2));
    }

    private void undoLastTankChange() {
        if (!gameStarted || tankCommandHistory.isEmpty()) {
            return;
        }
        tankCommandHistory.pop().undo();
    }

    private void bindGameKey(String actionName, int keyCode, Runnable action) {
        panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(keyCode, 0), actionName);
        panel.getActionMap().put(actionName, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                if (!chatOpen() || actionName.equals("open-chat")) action.run();
            }
        });
    }

    private void createWaitingPanel() {
        waitingPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        JLabel titleLabel = new JLabel("Waiting room", SwingConstants.CENTER);
        titleLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 28));
        waitingPanel.add(titleLabel, BorderLayout.NORTH);
        waitingPanel.add(statusLabel, BorderLayout.CENTER);

        blueButton.setBackground(BLUE);
        blueButton.setForeground(Color.WHITE);
        redButton.setBackground(RED);
        redButton.setForeground(Color.WHITE);
        blueButton.addActionListener(event -> session.chooseTeam("blue"));
        redButton.addActionListener(event -> session.chooseTeam("red"));

        ButtonGroup tankGroup = new ButtonGroup();
        for (String type : session.getTankFactory().getTankTypes()) {
            JToggleButton button = new JToggleButton();
            button.addActionListener(event -> {
                if (!session.isReady()) {
                    // Waiting room: change the tank directly. executeTankChange() only
                    // works once the game has started (in-game keys 1/2/3 with undo).
                    session.changeTank(type);
                }
            });
            tankGroup.add(button);
            tankButtons.put(type, button);
        }

        ButtonGroup engineGroup = new ButtonGroup();
        for (String type : Engine.TYPES) {
            JToggleButton button = new JToggleButton();
            button.addActionListener(event -> {
                if (!session.isReady()) {
                    session.changeEngine(type);
                }
            });
            engineGroup.add(button);
            engineButtons.put(type, button);
        }

        readyButton.setFont(readyButton.getFont().deriveFont(Font.BOLD, 16f));
        readyButton.addActionListener(event -> session.setReady(readyButton.isSelected()));

        JPanel choices = new JPanel(new GridLayout(4, 1, 10, 10));
        choices.add(lobbyRow("Team", List.of(blueButton, redButton)));
        choices.add(lobbyRow("Tank", List.copyOf(tankButtons.values())));
        choices.add(lobbyRow("Engine", List.copyOf(engineButtons.values())));
        choices.add(lobbyRow("", List.of(readyButton)));
        choices.setPreferredSize(new Dimension(Session.PANEL_W - 40, 310));
        waitingPanel.add(choices, BorderLayout.SOUTH);
    }

    private String tankButtonText(String tankType, Engine engine) {
        Tank preview = session.getTankFactory().createTank(tankType);
        preview.setEngine(engine);
        return String.format("<html><center><b>%s</b><br>HP %d &nbsp; Speed %d<br>%s</center></html>",
                capitalize(tankType), preview.getMaxHealth(), preview.getMovementSpeed(), preview.getCannon());
    }

    private String engineButtonText(String engineType, Tank tank) {
        Engine engine = Engine.create(engineType);
        return String.format("<html><center><b>%s</b><br>%d hp<br>Speed %d on a %s tank</center></html>",
                engine.getName(), engine.getHorsepower(),
                engine.calculateSpeed(tank.getWeight()), tank.getType());
    }

    private JPanel lobbyRow(String title, List<? extends JComponent> buttons) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        JLabel label = new JLabel(title);
        label.setPreferredSize(new Dimension(50, 0));
        row.add(label, BorderLayout.WEST);
        JPanel buttonPanel = new JPanel(new GridLayout(1, buttons.size(), 10, 0));
        buttons.forEach(buttonPanel::add);
        row.add(buttonPanel, BorderLayout.CENTER);
        return row;
    }

    private void setLobbyButtonsEnabled(boolean enabled) {
        blueButton.setEnabled(enabled);
        redButton.setEnabled(enabled);
        tankButtons.values().forEach(button -> button.setEnabled(enabled));
        engineButtons.values().forEach(button -> button.setEnabled(enabled));
        readyButton.setEnabled(enabled);
    }

    private void refreshLobby() {
        boolean ready = session.isReady();
        String team = session.getTeam();
        Tank tank = session.getCurrentTank();

        blueButton.setEnabled(!ready || "blue".equals(team));
        redButton.setEnabled(!ready || "red".equals(team));
        blueButton.setText("blue".equals(team) ? "Blue (your team)" : "Join Blue");
        redButton.setText("red".equals(team) ? "Red (your team)" : "Join Red");
        tankButtons.forEach((type, button) -> {
            boolean selected = type.equals(tank.getType());
            button.setText(tankButtonText(type, tank.getEngine()));
            button.setSelected(selected);
            button.setEnabled(!ready || selected);
        });
        engineButtons.forEach((type, button) -> {
            boolean selected = type.equals(tank.getEngine().getType());
            button.setText(engineButtonText(type, tank));
            button.setSelected(selected);
            button.setEnabled(!ready || selected);
        });
        readyButton.setEnabled(team != null);
        readyButton.setSelected(ready);
        readyButton.setText(ready ? "Ready! (click to cancel)" : "Ready");

        String choice = team == null
                ? "Choose a team, a tank and an engine, then press Ready."
                : String.format("Team: %s &nbsp;|&nbsp; Tank: %s (%s, %s, %s) &nbsp;|&nbsp; Engine: %s",
                        capitalize(team), capitalize(tank.getType()),
                        tank.getHull(), tank.getTreads().getName(), tank.getCannon(),
                        tank.getEngine().getName());
        statusLabel.setText("<html><center>" + choice + "<br><br>" + playersStatus() + "</center></html>");
    }

    private String playersStatus() {
        Map<String, Session.PlayerState> others = session.getOtherPlayers();
        if (others.isEmpty()) {
            return "Waiting for another player to join...";
        }
        List<String> notReady = others.entrySet().stream()
                .filter(entry -> !entry.getValue().ready())
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
        int readyCount = (others.size() - notReady.size()) + (session.isReady() ? 1 : 0);
        String summary = "Players ready: " + readyCount + " / " + (others.size() + 1);
        if (!session.isReady()) {
            return summary;
        }
        return notReady.isEmpty() ? summary : summary + "<br>Waiting for: " + String.join(", ", notReady);
    }

    private static String capitalize(String text) {
        return text.substring(0, 1).toUpperCase() + text.substring(1);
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
        if (gameStarted) return;
        if (session.isUsernameTaken()) {
            statusLabel.setText("Username taken. Restart with a different username.");
            setLobbyButtonsEnabled(false);
            return;
        }
        boolean ready = session.isReadyToStart();
        if (ready && !gameStarted) {
            remove(waitingPanel);
            add(panel, BorderLayout.CENTER);
            gameStarted = true;
        } else if (!gameStarted) {
            refreshLobby();
        }
        revalidate();
        repaint();
        if (ready && gameStarted && !panel.isFocusOwner()) {
            SwingUtilities.invokeLater(panel::requestFocusInWindow);
        }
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

            java.awt.geom.AffineTransform screenTransform = graphics2D.getTransform();
            graphics2D.translate(-cameraX(), -cameraY());
            groundTexture.draw(graphics2D, session.getMapWidth(), session.getMapHeight());
            graphics2D.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics2D.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            drawMap(graphics2D);
            drawArtifacts(graphics2D);

            Tank myTank = session.getCurrentTank();
            Composite oldComposite = graphics2D.getComposite();
            TankState myState = session.getMyState();
            if (session.isAlive()) {
                float myAlpha = myTank.getOpacity() * Math.max(0.5f, myState.visibility());
                graphics2D.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, myAlpha));
                drawTank(graphics2D, session.getMyX(), session.getMyY(), session.getTeam(), myTank,
                        session.getPlayerId() + " (you)", session.getHullAngle(), session.getTurretAngle());
                graphics2D.setComposite(oldComposite);
                drawStateEffect(graphics2D, session.getMyX(), session.getMyY(), myTank.getSize(), myState);
                Session.HealthState mine = session.getMyHealth();
                drawHealthBar(graphics2D, session.getMyX(), session.getMyY(), myTank.getSize(), mine.hp(), mine.max());
            }

            for (Map.Entry<String, Session.PlayerState> entry : session.getRemoteTanks().entrySet()) {
                Session.PlayerState player = entry.getValue();
                if (!player.ready() || session.isDestroyed(entry.getKey())) {
                    continue;
                }
                Tank remoteTank = session.getDisplayTank(player);
                session.applyTerrain(remoteTank, player.x(), player.y());
                TankState theirState = session.getTankState(entry.getKey());
                float alpha = remoteTank.getOpacity() * theirState.visibility();
                graphics2D.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
                drawTank(graphics2D, player.x(), player.y(), player.team(), remoteTank,
                        entry.getKey(), player.hullAngle(), player.turretAngle());
                Session.HealthState theirs = session.getHealthOf(entry.getKey());
                int max = theirs == null ? remoteTank.getMaxHealth() : theirs.max();
                drawHealthBar(graphics2D, player.x(), player.y(), remoteTank.getSize(),
                        theirs == null ? max : theirs.hp(), max);   // faded too, so it doesn't give them away
                graphics2D.setComposite(oldComposite);
                drawStateEffect(graphics2D, player.x(), player.y(), remoteTank.getSize(), theirState);
            }

            drawBullets(graphics2D);
            drawExplosions(graphics2D);
            graphics2D.setTransform(screenTransform);
            scoreboard.draw(graphics2D, session.getRedScore(), session.getBlueScore());
            drawCombatLog(graphics2D);

            graphics2D.setColor(new Color(255, 255, 255, 200));
            graphics2D.fillRoundRect(7, 5, 328, 206, 12, 12);
            graphics2D.setColor(Color.BLACK);
            graphics2D.drawString("Tank: " + myTank.getType().toUpperCase(), 15, 20);
            Session.HealthState myHealth = session.getMyHealth();
            graphics2D.drawString("HP: " + myHealth.hp() + " / " + myHealth.max(), 15, 42);
            graphics2D.drawString(String.format("Speed: %.1f", myTank.getCurrentSpeed()), 15, 64);
            graphics2D.drawString("Engine: " + myTank.getEngine().getName()
                    + " (" + myTank.getEngine().getHorsepower() + " hp)", 15, 86);
            graphics2D.drawString("Cannon: " + myTank.getCannon().getName(), 15, 108);
            drawReloadBar(graphics2D, 15, 114);
            graphics2D.setColor(Color.BLACK);
            graphics2D.drawString("State: " + stateText(myState), 15, 138);
            String fireRate = session.getWeaponState() instanceof RapidFireState
                    ? "RAPID FIRE " + session.getWeaponSecondsLeft() + " s" : "normal";
            graphics2D.drawString("Medkits: " + session.getMedkits() + "   Fire rate: " + fireRate, 15, 160);
            graphics2D.drawString("Rewind charges: " + session.getRewindCharges() + "   R: rewind 5 s", 15, 182);
            graphics2D.drawString("1/2/3: tank   E: medkit   Left mouse: fire", 15, 204);

            if (session.isEliminated()) {
                drawOverlay(graphics2D, "GAME OVER", "Your team has no bases left. You lose.");
            } else if (!session.isAlive()) {
                drawOverlay(graphics2D, "DESTROYED", "Respawning in " + session.getRespawnSecondsLeft() + " s");
            }
        }

        private String stateText(TankState state) {
            String name = state.getName().toUpperCase();
            int left = session.getStateSecondsLeft();
            return switch (state.getName()) {
                case "healing" -> name + " " + left + " s (can't move or fire)";
                case "camouflaged" -> name + " " + left + " s (faster, no capturing)";
                default -> name;
            };
        }

        private void drawStateEffect(Graphics2D g, int x, int y, int size, TankState state) {
            if (state instanceof HealingState) {
                double pulse = (System.currentTimeMillis() % 600) / 600.0;
                int r = (int) Math.round(size * (0.75 + 0.25 * pulse));
                int cx = x + size / 2, cy = y + size / 2;
                g.setColor(new Color(40, 200, 90));
                g.drawOval(cx - r, cy - r, r * 2, r * 2);
                g.drawString("+", cx - 3, y - 16);
            }
        }

        private void drawHealthBar(Graphics2D g, int x, int y, int size, int hp, int max) {
            int barY = y + size + 3;
            double share = max <= 0 ? 0 : Math.max(0, Math.min(1, hp / (double) max));
            g.setColor(new Color(60, 60, 60));
            g.fillRect(x, barY, size, 4);
            g.setColor(share > 0.5 ? new Color(60, 190, 75) : share > 0.25 ? new Color(235, 170, 30) : new Color(220, 50, 40));
            g.fillRect(x, barY, (int) Math.round(size * share), 4);
        }

        private void drawReloadBar(Graphics2D g, int x, int y) {
            double progress = session.getReloadProgress();
            g.setColor(new Color(200, 200, 200));
            g.fillRect(x, y, 120, 6);
            boolean rapid = session.getWeaponState() instanceof RapidFireState;
            g.setColor(progress >= 1 ? new Color(60, 160, 75) : rapid ? new Color(225, 150, 30) : new Color(120, 120, 120));
            g.fillRect(x, y, (int) Math.round(120 * progress), 6);
        }

        private void drawBullets(Graphics2D g) {
            for (Session.BulletView bullet : session.getBullets()) {
                int r = bullet.radius();
                int bx = (int) Math.round(bullet.x()) - r;
                int by = (int) Math.round(bullet.y()) - r;
                g.setColor("neutral".equals(bullet.team()) ? new Color(105, 118, 86) : "blue".equals(bullet.team()) ? DARK_BLUE : DARK_RED);
                g.fillOval(bx, by, r * 2, r * 2);
                g.setColor(Color.BLACK);
                g.drawOval(bx, by, r * 2, r * 2);
            }
        }

        private void drawExplosions(Graphics2D g) {
            Composite oldComposite = g.getComposite();
            for (Session.ExplosionView explosion : session.getExplosions()) {
                double p = explosion.progress();
                int r = (int) Math.round(explosion.radius() * (0.4 + 0.6 * p));   // grows...
                float alpha = (float) Math.max(0, 0.85 * (1 - p));               // ...and fades
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
                int cx = (int) Math.round(explosion.x()), cy = (int) Math.round(explosion.y());
                g.setColor(new Color(255, 150, 30));
                g.fillOval(cx - r, cy - r, r * 2, r * 2);
                g.setColor(new Color(255, 230, 120));
                g.fillOval(cx - r / 2, cy - r / 2, r, r);
            }
            g.setComposite(oldComposite);
        }

        /** Recent kills, under the scoreboard. */
        private void drawCombatLog(Graphics2D g) {
            List<String> lines = session.getCombatLog();
            FontMetrics metrics = g.getFontMetrics();
            int y = 82;
            for (String line : lines) {
                g.setColor(new Color(20, 20, 20));
                g.drawString(line, 785 - metrics.stringWidth(line), y);
                y += 16;
            }
        }

        private void drawOverlay(Graphics2D g, String title, String subtitle) {
            Composite oldComposite = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.55f));
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setComposite(oldComposite);
            Font oldFont = g.getFont();
            g.setColor(Color.WHITE);
            g.setFont(oldFont.deriveFont(Font.BOLD, 42f));
            FontMetrics big = g.getFontMetrics();
            g.drawString(title, (getWidth() - big.stringWidth(title)) / 2, getHeight() / 2 - 10);
            g.setFont(oldFont.deriveFont(Font.PLAIN, 18f));
            FontMetrics small = g.getFontMetrics();
            g.drawString(subtitle, (getWidth() - small.stringWidth(subtitle)) / 2, getHeight() / 2 + 25);
            g.setFont(oldFont);
        }

        private void drawTank(Graphics2D graphics2D, int x, int y, String team, Tank tank,
                              String label, double hullAngle, double turretAngle) {
            int size = tank.getSize();
            tankSkins.getSkin(team).draw(graphics2D, x, y, size, hullAngle, turretAngle);
            tankDisplay.draw(graphics2D, x, y, size, label, tank);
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
            int baseNumber = 0;
            for (MapObject object : session.getMapObjects()) {
                graphics2D.setColor(object.getColor());
                if (object instanceof GroundObject) {
                    graphics2D.fillRect(object.getX(), object.getY(), object.getWidth(), object.getHeight());
                } else if (object instanceof Wall) {
                    graphics2D.fillRect(object.getX(), object.getY(), object.getWidth(), object.getHeight());
                } else if (object instanceof RespawnBeacon) {
                    graphics2D.fillRect(object.getX(), object.getY(), object.getWidth(), object.getHeight());
                    graphics2D.setColor(Color.WHITE);
                    graphics2D.drawRect(object.getX(), object.getY(), object.getWidth(), object.getHeight());
                    graphics2D.drawString("B", object.getX() + object.getWidth() / 2 - 4,
                            object.getY() + object.getHeight() / 2 + 5);
                } else if (object instanceof Base base) {
                    Session.BaseCaptureState state = session.getBaseCaptureState(base.getX(), base.getY());
                    baseDisplay.draw(graphics2D, base, state == null ? null : state.team(),
                            state == null ? 0.0 : state.progress());
                    String label = "B" + (++baseNumber);
                    graphics2D.setColor(Color.BLACK);
                    graphics2D.fillRoundRect(base.getX()+base.getWidth()/2-14,base.getY()-19,28,17,5,5);
                    graphics2D.setColor(Color.WHITE);
                    graphics2D.drawString(label,base.getX()+base.getWidth()/2-8,base.getY()-6);
                }
            }
        }
    }
}
