package client;

import shared.Artifact;
import shared.Base;
import shared.MapObjects;
import shared.RespawnBeacon;
import shared.Tank;
import shared.Wall;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;

import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class VisualGraphics extends JFrame {

    private static final Color LIGHT_BLUE =
            new Color(130, 180, 255);

    private static final Color MEDIUM_BLUE =
            new Color(55, 125, 230);

    private static final Color HEAVY_BLUE =
            new Color(20, 65, 160);

    private static final Color LIGHT_RED =
            new Color(255, 130, 130);

    private static final Color MEDIUM_RED =
            new Color(235, 70, 70);

    private static final Color HEAVY_RED =
            new Color(170, 25, 25);

    private static final Color BLUE =
            new Color(55, 125, 235);

    private static final Color DARK_BLUE =
            new Color(20, 70, 160);

    private static final Color RED =
            new Color(235, 75, 75);

    private static final Color DARK_RED =
            new Color(160, 25, 25);

    private final Session session;

    private final shared.Map map =
            new shared.Map();

    private final GamePanel panel =
            new GamePanel();

    private final Set<Integer> pressedKeys =
            ConcurrentHashMap.newKeySet();

    private final JLabel statusLabel =
            new JLabel(
                    "Choose a team to join the match",
                    SwingConstants.CENTER
            );

    private final JPanel waitingPanel =
            new JPanel(
                    new BorderLayout(12, 12)
            );

    private final JButton blueButton =
            new JButton("Join Blue");

    private final JButton redButton =
            new JButton("Join Red");

    public VisualGraphics(Session session) {

        this.session = session;

        setTitle(
                "Tanks prototype - "
                        + session.getPlayerId()
        );

        setDefaultCloseOperation(
                JFrame.EXIT_ON_CLOSE
        );

        setResizable(false);

        setLayout(
                new BorderLayout()
        );

        createWaitingPanel();

        waitingPanel.setPreferredSize(
                new Dimension(
                        Session.PANEL_W,
                        Session.PANEL_H
                )
        );

        add(
                waitingPanel,
                BorderLayout.CENTER
        );

        panel.setFocusable(true);

        panel.addKeyListener(
                new KeyAdapter() {

                    @Override
                    public void keyPressed(KeyEvent event) {

                            switch (event.getKeyCode()) {

                                case KeyEvent.VK_1:
                                    session.changeTank("light");
                                    return;

                                case KeyEvent.VK_2:
                                    session.changeTank("medium");
                                    return;

                                case KeyEvent.VK_3:
                                    session.changeTank("heavy");
                                    return;

                                default:
                                    break;
                            }

                            pressedKeys.add(
                                    event.getKeyCode()
                            );
                    }


                    @Override
                    public void keyReleased(
                            KeyEvent event) {

                        pressedKeys.remove(
                                event.getKeyCode()
                        );
                    }
                }
        );

        session.setUpdateListener(
                () ->
                        SwingUtilities.invokeLater(
                                this::refreshView
                        )
        );

        Timer movementTimer =
                new Timer(
                        16,
                        event -> {

                            if (session.isReadyToStart()) {

                                session.move(

                                        pressedKeys.contains(
                                                KeyEvent.VK_UP
                                        )
                                        ||
                                        pressedKeys.contains(
                                                KeyEvent.VK_W
                                        ),

                                        pressedKeys.contains(
                                                KeyEvent.VK_DOWN
                                        )
                                        ||
                                        pressedKeys.contains(
                                                KeyEvent.VK_S
                                        ),

                                        pressedKeys.contains(
                                                KeyEvent.VK_LEFT
                                        )
                                        ||
                                        pressedKeys.contains(
                                                KeyEvent.VK_A
                                        ),

                                        pressedKeys.contains(
                                                KeyEvent.VK_RIGHT
                                        )
                                        ||
                                        pressedKeys.contains(
                                                KeyEvent.VK_D
                                        )
                                );
                            }
                        }
                );

        movementTimer.start();

        pack();

        setVisible(true);

        refreshView();
    }

    private void createWaitingPanel() {

        JLabel titleLabel =
                new JLabel(
                        "Waiting room",
                        SwingConstants.CENTER
                );

        titleLabel.setFont(
                new Font(
                        Font.SANS_SERIF,
                        Font.BOLD,
                        28
                )
        );

        waitingPanel.add(
                titleLabel,
                BorderLayout.NORTH
        );

        waitingPanel.add(
                statusLabel,
                BorderLayout.CENTER
        );

        JPanel teamButtons =
                new JPanel(
                        new GridLayout(
                                1,
                                2,
                                12,
                                12
                        )
                );

        blueButton.setBackground(BLUE);

        blueButton.setForeground(
                Color.WHITE
        );

        blueButton.addActionListener(
                event ->
                        session.chooseTeam("blue")
        );

        redButton.setBackground(RED);

        redButton.setForeground(
                Color.WHITE
        );

        redButton.addActionListener(
                event ->
                        session.chooseTeam("red")
        );


        teamButtons.add(
                blueButton
        );

        teamButtons.add(
                redButton
        );


        waitingPanel.add(
                teamButtons,
                BorderLayout.SOUTH
        );
    }

    private void refreshView() {

        boolean ready =
                session.isReadyToStart();


        if (ready) {

            remove(
                    waitingPanel
            );

            add(
                    panel,
                    BorderLayout.CENTER
            );

            panel.requestFocusInWindow();

        } else {

            statusLabel.setText(
                    session.getTeam() == null

                            ? "Choose a team to join the match"

                            : "Team selected: "
                            + session.getTeam()
                            + ". Waiting for the other players..."
            );


            blueButton.setEnabled(
                    session.getTeam() == null
            );

            redButton.setEnabled(
                    session.getTeam() == null
            );
        }


        revalidate();

        repaint();
    }

    private Color getTankColor(
            String team,
            String tankType) {

        if ("red".equalsIgnoreCase(team)) {

            return switch (
                    tankType == null
                            ? "medium"
                            : tankType.toLowerCase()
            ) {

                case "light" ->
                        LIGHT_RED;

                case "medium" ->
                        MEDIUM_RED;

                case "heavy" ->
                        HEAVY_RED;

                default ->
                        MEDIUM_RED;
            };
        }


        if ("blue".equalsIgnoreCase(team)) {

            return switch (
                    tankType == null
                            ? "medium"
                            : tankType.toLowerCase()
            ) {

                case "light" ->
                        LIGHT_BLUE;

                case "medium" ->
                        MEDIUM_BLUE;

                case "heavy" ->
                        HEAVY_BLUE;

                default ->
                        MEDIUM_BLUE;
            };
        }

        return Color.GRAY;
    }

    private final class GamePanel
            extends JPanel {

        GamePanel() {

            setBackground(
                    Color.WHITE
            );

            setPreferredSize(
                    new Dimension(
                            Session.PANEL_W,
                            Session.PANEL_H
                    )
            );
        }


        @Override
        protected void paintComponent(
                Graphics graphics) {

            super.paintComponent(
                    graphics
            );

            Graphics2D graphics2D =
                    (Graphics2D) graphics;


            graphics2D.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            drawMap(
                    graphics2D
            );

            drawArtifacts(
                    graphics2D
            );

            drawLocalPlayer(
                    graphics2D
            );

            drawOtherPlayers(
                    graphics2D
            );

            drawHud(
                    graphics2D
            );
        }

        private void drawLocalPlayer(
                Graphics2D graphics2D) {

            Tank tank =
                    session.getCurrentTank();


            if (tank == null) {
                return;
            }


            int x =
                    session.getMyX();

            int y =
                    session.getMyY();

            int size =
                    tank.getSize();

            graphics2D.setColor(
                    getTankColor(
                            session.getTeam(),
                            tank.getType()
                    )
            );

            graphics2D.fillRect(
                    x,
                    y,
                    size,
                    size
            );

            graphics2D.setColor(
                    Color.BLACK
            );

            graphics2D.drawRect(
                    x,
                    y,
                    size - 1,
                    size - 1
            );

            graphics2D.drawString(
                    tank.getType().toUpperCase(),
                    x,
                    y - 22
            );

            graphics2D.drawString(
                    session.getPlayerId()
                            + " (you)",
                    x - 10,
                    y - 8
            );
        }

        private void drawOtherPlayers(
                Graphics2D graphics2D) {

            for (
                    Map.Entry<
                            String,
                            Session.PlayerState
                            > entry
                    : session
                    .getOtherPlayers()
                    .entrySet()
            ) {

                String playerId =
                        entry.getKey();

                Session.PlayerState player =
                        entry.getValue();

                String tankType =
                        player.tankType() == null
                                ? "medium"
                                : player.tankType();

                Tank tank =
                        session
                                .getTankFactory()
                                .createTank(
                                        tankType
                                );

                int x =
                        player.x();

                int y =
                        player.y();

                int size =
                        tank.getSize();

                graphics2D.setColor(
                        getTankColor(
                                player.team(),
                                tankType
                        )
                );

                graphics2D.fillRect(
                        x,
                        y,
                        size,
                        size
                );

                graphics2D.setColor(
                        Color.BLACK
                );

                graphics2D.drawRect(
                        x,
                        y,
                        size - 1,
                        size - 1
                );


                /*
                 * Tank type.
                 */
                graphics2D.drawString(
                        tankType.toUpperCase(),
                        x,
                        y - 22
                );


                /*
                 * Player name.
                 */
                graphics2D.drawString(
                        playerId,
                        x,
                        y - 8
                );
            }
        }

        private void drawHud(
                Graphics2D graphics2D) {

            Tank tank =
                    session.getCurrentTank();


            if (tank == null) {
                return;
            }

            graphics2D.setColor(
                    Color.BLACK
            );


            graphics2D.drawString(
                    "Tank: "
                            + tank.getType().toUpperCase(),
                    10,
                    20
            );


            graphics2D.drawString(
                    "HP: "
                            + tank.getMaxHealth(),
                    10,
                    40
            );


            graphics2D.drawString(
                    "Speed: "
                            + tank.getMovementSpeed(),
                    10,
                    60
            );


            graphics2D.drawString(
                    "1: Light   2: Medium   3: Heavy",
                    10,
                    80
            );
        }

        private void drawArtifacts(
                Graphics2D graphics2D) {

            for (
                    Artifact artifact
                    : session.getArtifacts()
            ) {

                int x =
                        artifact.getX();

                int y =
                        artifact.getY();


                graphics2D.setColor(
                        artifact.getColor()
                );


                graphics2D.fillRoundRect(
                        x,
                        y,
                        artifact.getWidth(),
                        artifact.getHeight(),
                        6,
                        6
                );


                graphics2D.setColor(
                        Color.WHITE
                );


                graphics2D.drawString(
                        artifact
                                .getType()
                                .substring(
                                        0,
                                        1
                                )
                                .toUpperCase(),
                        x + 6,
                        y + 15
                );
            }
        }

        private void drawMap(
                Graphics2D graphics2D) {

            for (
                    MapObjects object
                    : map.getObjects()
            ) {

                graphics2D.setColor(
                        object.getColor()
                );

                if (object instanceof Wall) {

                    graphics2D.fillRect(
                            object.getX(),
                            object.getY(),
                            object.getWidth(),
                            object.getHeight()
                    );
                }

                else if (
                        object instanceof RespawnBeacon
                ) {

                    graphics2D.fillRect(
                            object.getX(),
                            object.getY(),
                            object.getWidth(),
                            object.getHeight()
                    );


                    graphics2D.setColor(
                            Color.WHITE
                    );


                    graphics2D.drawRect(
                            object.getX(),
                            object.getY(),
                            object.getWidth() - 1,
                            object.getHeight() - 1
                    );


                    graphics2D.drawString(
                            "B",
                            object.getX()
                                    + object.getWidth() / 2
                                    - 4,
                            object.getY()
                                    + object.getHeight() / 2
                                    + 5
                    );
                }

                else if (
                        object instanceof Base base
                ) {

                    graphics2D.fillRect(
                            object.getX(),
                            object.getY(),
                            object.getWidth(),
                            object.getHeight()
                    );


                    graphics2D.setColor(
                            Color.WHITE
                    );


                    graphics2D.drawString(
                            base.getTeam() == null
                                    ? "-"
                                    : base.getTeam(),
                            object.getX() + 16,
                            object.getY() + 30
                    );
                }
            }
        }
    }
}