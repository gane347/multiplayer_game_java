package client;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

import shared.Artifact;
import shared.ArtifactFactory;
import shared.DefaultMapObjectAbstractFactory;
import shared.MapObjectAbstractFactory;
import shared.RespawnBeacon;
import shared.MapObjects;
import shared.Tank;
import shared.TankFactory;
import shared.Wall;

import java.awt.Rectangle;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Session {

    public static final int PANEL_W = 800;
    public static final int PANEL_H = 600;

    private static final Pattern ID_PATTERN =
            Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"");

    private static final Pattern TEAM_PATTERN =
            Pattern.compile("\"team\"\\s*:\\s*\"(blue|red)\"");

    private static final Pattern TANK_PATTERN =
            Pattern.compile("\"tank\"\\s*:\\s*\"(light|medium|heavy)\"");

    private static final Pattern POSITION_PATTERN =
            Pattern.compile(
                    "\"x\"\\s*:\\s*(-?\\d+)\\s*,\\s*\"y\"\\s*:\\s*(-?\\d+)"
            );

    private static final Pattern ARTIFACT_ID_PATTERN =
            Pattern.compile("\"artifactId\"\\s*:\\s*\"([^\"]+)\"");

    private static final Pattern KIND_PATTERN =
            Pattern.compile("\"kind\"\\s*:\\s*\"([^\"]+)\"");

    private static Session instance;

    private final MapObjectAbstractFactory abstractFactory =
            new DefaultMapObjectAbstractFactory();

    private final ArtifactFactory artifactFactory =
            abstractFactory.createArtifactFactory();

    private final TankFactory tankFactory =
            abstractFactory.createTankFactory();


    private final shared.Map map = new shared.Map();

    private final Map<String, Artifact> artifacts =
            new ConcurrentHashMap<>();

    private final Set<String> requestedPickups =
            ConcurrentHashMap.newKeySet();

    private final String playerId;

    private volatile int myX = 100;
    private volatile int myY = 100;

    private volatile String team;

    private volatile Tank currentTank;

    private final Map<String, PlayerState> otherPlayers =
            new ConcurrentHashMap<>();


    private volatile Runnable updateListener = () -> { };

    private WebSocketClient wsClient;


    private Session(String playerId, String serverUri) {

        this.playerId = playerId;
    
        currentTank = tankFactory.createTank("medium");

        connect(serverUri);
    }


    public static synchronized Session getInstance(
            String playerId,
            String serverUri) {

        if (instance == null) {
            instance = new Session(playerId, serverUri);
        }

        return instance;
    }


    public String getPlayerId() {
        return playerId;
    }

    public int getMyX() {
        return myX;
    }

    public int getMyY() {
        return myY;
    }

    public String getTeam() {
        return team;
    }

    public Tank getCurrentTank() {
        return currentTank;
    }

    public TankFactory getTankFactory() {
        return tankFactory;
    }


    public boolean isReadyToStart() {

        if (team == null || otherPlayers.isEmpty()) {
            return false;
        }

        return otherPlayers.values()
                .stream()
                .allMatch(player -> player.team() != null);
    }

    public Map<String, PlayerState> getOtherPlayers() {
        return new HashMap<>(otherPlayers);
    }

    public List<Artifact> getArtifacts() {
        return List.copyOf(artifacts.values());
    }


    public void chooseTeam(String selectedTeam) {

        if (!"blue".equals(selectedTeam)
                && !"red".equals(selectedTeam)) {
            return;
        }

        team = selectedTeam;

        RespawnBeacon beacon =
                map.getRespawnBeacon(selectedTeam);

        myX = beacon.getX();
        myY = beacon.getY();

        sendTeamSelection();

      
        sendPosition();

        updateListener.run();
    }


    public void changeTank(String tankType) {

     
        if (!tankFactory.getTankTypes().contains(tankType)) {
            return;
        }
   
        currentTank = tankFactory.createTank(tankType);
  
        sendTankSelection();

        sendPosition();

        updateListener.run();
    }


    public void setUpdateListener(Runnable updateListener) {

        this.updateListener =
                updateListener == null
                        ? () -> { }
                        : updateListener;
    }


    public void move(
            boolean up,
            boolean down,
            boolean left,
            boolean right) {

        int horizontalDirection =
                (right ? 1 : 0) - (left ? 1 : 0);

        int verticalDirection =
                (down ? 1 : 0) - (up ? 1 : 0);

        if (horizontalDirection == 0
                && verticalDirection == 0) {
            return;
        }

        int moveStep = currentTank.getMovementSpeed();

        int tankSize = currentTank.getSize();

        int nextX = clamp(
                myX + horizontalDirection * moveStep,
                0,
                PANEL_W - tankSize
        );

        int nextY = clamp(
                myY + verticalDirection * moveStep,
                0,
                PANEL_H - tankSize
        );

        if (!collidesWithWall(nextX, myY)) {
            myX = nextX;
        }

        if (!collidesWithWall(myX, nextY)) {
            myY = nextY;
        }

        sendPosition();

        checkArtifactPickup();

        updateListener.run();
    }

    private void checkArtifactPickup() {

        if (team == null) {
            return;
        }

        int tankSize = currentTank.getSize();

        Rectangle playerBounds =
                new Rectangle(
                        myX,
                        myY,
                        tankSize,
                        tankSize
                );

        for (Artifact artifact : artifacts.values()) {

            Rectangle artifactBounds =
                    new Rectangle(
                            artifact.getX(),
                            artifact.getY(),
                            artifact.getWidth(),
                            artifact.getHeight()
                    );

            if (playerBounds.intersects(artifactBounds)
                    && requestedPickups.add(artifact.getId())) {

                send(String.format(
                        "{\"type\":\"artifactPickup\"," +
                        "\"id\":\"%s\"," +
                        "\"artifactId\":\"%s\"}",
                        playerId,
                        artifact.getId()
                ));
            }
        }
    }

    private boolean collidesWithWall(int x, int y) {

        int tankSize = currentTank.getSize();

        Rectangle playerBounds =
                new Rectangle(
                        x,
                        y,
                        tankSize,
                        tankSize
                );

        for (MapObjects object : map.getObjects()) {

            if (object instanceof Wall wall) {

                Rectangle wallBounds =
                        new Rectangle(
                                wall.getX(),
                                wall.getY(),
                                wall.getWidth(),
                                wall.getHeight()
                        );

                if (playerBounds.intersects(wallBounds)) {
                    return true;
                }
            }
        }

        return false;
    }

    private void connect(String serverUri) {

        try {

            wsClient =
                    new WebSocketClient(new URI(serverUri)) {

                        @Override
                        public void onOpen(
                                ServerHandshake handshakedata) {

                            System.out.println(
                                    "[client:"
                                            + playerId
                                            + "] connected to "
                                            + serverUri
                            );

                            send(String.format(
                                    "{\"type\":\"join\"," +
                                    "\"id\":\"%s\"}",
                                    playerId
                            ));
                        }

                        @Override
                        public void onMessage(String message) {
                            handleIncoming(message);
                        }

                        @Override
                        public void onClose(
                                int code,
                                String reason,
                                boolean remote) {

                            System.out.println(
                                    "[client:"
                                            + playerId
                                            + "] disconnected: "
                                            + reason
                            );
                        }

                        @Override
                        public void onError(Exception ex) {

                            System.err.println(
                                    "[client:"
                                            + playerId
                                            + "] error: "
                                            + ex.getMessage()
                            );
                        }
                    };

            wsClient.connect();

        } catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    private void sendPosition() {

        send(String.format(
                "{\"type\":\"position\"," +
                "\"id\":\"%s\"," +
                "\"x\":%d," +
                "\"y\":%d," +
                "\"team\":\"%s\"," +
                "\"tank\":\"%s\"}",
                playerId,
                myX,
                myY,
                team,
                currentTank.getType()
        ));
    }


    private void sendTeamSelection() {

        send(String.format(
                "{\"type\":\"team\"," +
                "\"id\":\"%s\"," +
                "\"team\":\"%s\"}",
                playerId,
                team
        ));
    }


    private void sendTankSelection() {

        send(String.format(
                "{\"type\":\"tankChange\"," +
                "\"id\":\"%s\"," +
                "\"tank\":\"%s\"}",
                playerId,
                currentTank.getType()
        ));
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

        Matcher idMatcher =
                ID_PATTERN.matcher(message);

        if (!idMatcher.find()) {
            return;
        }

        String id = idMatcher.group(1);

        if (id.equals(playerId)) {
            return;
        }

        if (message.contains("\"type\":\"leave\"")) {

            otherPlayers.remove(id);

        } else {

            PlayerState previous =
                    otherPlayers.get(id);

            Matcher teamMatcher =
                    TEAM_PATTERN.matcher(message);

            String remoteTeam =
                    teamMatcher.find()
                            ? teamMatcher.group(1)
                            : previous == null
                                    ? null
                                    : previous.team();

            Matcher positionMatcher =
                    POSITION_PATTERN.matcher(message);

            boolean hasPosition =
                    positionMatcher.find();

            int remoteX =
                    hasPosition
                            ? Integer.parseInt(
                                    positionMatcher.group(1))
                            : previous == null
                                    ? 100
                                    : previous.x();

            int remoteY =
                    hasPosition
                            ? Integer.parseInt(
                                    positionMatcher.group(2))
                            : previous == null
                                    ? 100
                                    : previous.y();

            Matcher tankMatcher =
                    TANK_PATTERN.matcher(message);

            String remoteTank;

            if (tankMatcher.find()) {

                remoteTank =
                        tankMatcher.group(1);

            } else if (previous != null
                    && previous.tankType() != null) {

                remoteTank =
                        previous.tankType();

            } else {

                remoteTank = "medium";
            }

            otherPlayers.put(
                    id,
                    new PlayerState(
                            remoteX,
                            remoteY,
                            remoteTeam,
                            remoteTank
                    )
            );
        }

        updateListener.run();
    }

    private void handleArtifactSpawn(String message) {

        Matcher idMatcher =
                ARTIFACT_ID_PATTERN.matcher(message);

        Matcher kindMatcher =
                KIND_PATTERN.matcher(message);

        Matcher positionMatcher =
                POSITION_PATTERN.matcher(message);

        if (!idMatcher.find()
                || !kindMatcher.find()
                || !positionMatcher.find()) {

            return;
        }

        Artifact artifact =
                artifactFactory.createArtifact(
                        kindMatcher.group(1),
                        idMatcher.group(1),
                        Integer.parseInt(
                                positionMatcher.group(1)
                        ),
                        Integer.parseInt(
                                positionMatcher.group(2)
                        )
                );

        artifacts.put(
                artifact.getId(),
                artifact
        );

        checkArtifactPickup();

        updateListener.run();
    }

    private void handleArtifactRemove(String message) {

        Matcher idMatcher =
                ARTIFACT_ID_PATTERN.matcher(message);

        if (!idMatcher.find()) {
            return;
        }

        String artifactId =
                idMatcher.group(1);

        artifacts.remove(artifactId);

        requestedPickups.remove(artifactId);

        updateListener.run();
    }

    private int clamp(
            int value,
            int min,
            int max) {

        return Math.max(
                min,
                Math.min(max, value)
        );
    }

    public record PlayerState(
            int x,
            int y,
            String team,
            String tankType
    ) {
    }
}