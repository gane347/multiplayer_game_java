package server;

import java.awt.Rectangle;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import shared.artifact.Artifact;
import shared.artifact.ArtifactFactory;
import shared.artifact.DefaultArtifactFactory;
import shared.map.AbstractMap;
import shared.map.Base;
import shared.map.GameMapFactory;
import shared.map.MapObject;

public final class GameMediator {
    private static final int MAX_ARTIFACTS = 10;
    private static final int SPAWN_ATTEMPTS = 10;
    private static final long CAPTURE_DURATION_NANOS = TimeUnit.SECONDS.toNanos(4);
    private static final Pattern ID_PATTERN = Pattern.compile("\\\"id\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
    private static final Pattern ARTIFACT_ID_PATTERN = Pattern.compile("\"artifactId\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern X_PATTERN = Pattern.compile("\"x\"\\s*:\\s*(-?\\d+)");
    private static final Pattern Y_PATTERN = Pattern.compile("\"y\"\\s*:\\s*(-?\\d+)");
    private static final Pattern TEAM_PATTERN = Pattern.compile("\"team\"\\s*:\\s*\"(red|blue)\"");

    private final Consumer<String> broadcast;
    private final ArtifactFactory artifactFactory;
    private final Map<String, Artifact> artifacts = new ConcurrentHashMap<>();
    private final AbstractMap gameMap;
    private final Map<String, Integer> teamScores = new ConcurrentHashMap<>();
    private final Map<String, String> playerPositions = new ConcurrentHashMap<>();
    private final Map<String, CaptureProgress> captureProgress = new ConcurrentHashMap<>();
    private final Combat combat;
    private final Random random = new Random();

    private static final class CaptureProgress {
        private final String team;
        private final long startedAtNanos;

        private CaptureProgress(String team, long startedAtNanos) {
            this.team = team;
            this.startedAtNanos = startedAtNanos;
        }
    }

    public GameMediator(Consumer<String> broadcast) {
        this(broadcast, GameMapFactory.create());
    }

    public GameMediator(Consumer<String> broadcast, AbstractMap gameMap) {
        this.broadcast = Objects.requireNonNull(broadcast, "broadcast");
        this.gameMap = Objects.requireNonNull(gameMap, "gameMap");
        this.artifactFactory = new DefaultArtifactFactory(gameMap);
        this.combat = new Combat(gameMap, this.broadcast);
        teamScores.put("red", 0);
        teamScores.put("blue", 0);
    }

    public void start() {
        combat.start();
    }

    public void onFire(String message) {
        combat.onFire(message);
    }

    public void onUseMedkit(String message) {
        combat.onUseMedkit(message);
    }

    public void onPosition(String message) {
        String playerId = extractId(message);
        if (playerId != null) {
            playerPositions.put(playerId, message);
        }
        combat.onPosition(message);
        handleBaseCapture(message);
    }

    public void onPlayerDisconnected(String playerId) {
        if (playerId != null) {
            playerPositions.remove(playerId);
        }
        combat.removePlayer(playerId);
    }

    public void sendStateTo(Consumer<String> client) {
        for (Artifact artifact : artifacts.values()) {
            client.accept(spawnMessage(artifact));
        }
        client.accept(String.format("{\"type\":\"scoreUpdate\",\"redScore\":%d,\"blueScore\":%d}",
                teamScores.get("red"), teamScores.get("blue")));
        for (MapObject object : gameMap.getObjects()) {
            if (object instanceof Base base) {
                String owner = base.getTeam() == null ? "neutral" : base.getTeam();
                client.accept(String.format("{\"type\":\"baseState\",\"baseX\":%d,\"baseY\":%d,\"owner\":\"%s\",\"redScore\":%d,\"blueScore\":%d}",
                        base.getX(), base.getY(), owner, teamScores.get("red"), teamScores.get("blue")));
            }
        }
        combat.sendStateTo(client);
    }

    public void spawnArtifact() {
        if (artifacts.size() >= MAX_ARTIFACTS) {
            return;
        }
        List<String> types = artifactFactory.getArtifactTypes();
        String type = types.get(random.nextInt(types.size()));

        for (int attempt = 0; attempt < SPAWN_ATTEMPTS; attempt++) {
            Artifact artifact = artifactFactory.createArtifact(type);
            if (!overlapsAnotherArtifact(artifact)) {
                artifacts.put(artifact.getId(), artifact);
                broadcast.accept(spawnMessage(artifact));
                System.out.println("[server] spawned " + type + " " + artifact.getId()
                        + " at " + artifact.getX() + "," + artifact.getY());
                return;
            }
        }
    }

    public void clearArtifacts() {
        artifacts.clear();
    }

    public void handleArtifactPickup(String message) {
        Matcher matcher = ARTIFACT_ID_PATTERN.matcher(message);
        if (!matcher.find()) {
            return;
        }
        String artifactId = matcher.group(1);
        String playerId = extractId(message);
        if (!combat.canPickUp(playerId)) {
            return;
        }
        Artifact artifact = artifacts.remove(artifactId);
        if (artifact != null) {
            broadcast.accept(String.format("{\"type\":\"artifactRemove\",\"artifactId\":\"%s\",\"by\":\"%s\"}",
                    artifactId, playerId));
            System.out.println("[server] " + playerId + " picked up " + artifact.getType() + " " + artifactId);
            combat.onArtifactPicked(playerId, artifact);
        }
    }

    public void updateBaseCapture() {
        String currentPosition = playerPositions.values().stream().findFirst().orElse(null);
        if (currentPosition != null) {
            handleBaseCapture(currentPosition);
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
                broadcast.accept(event);
                System.out.println("[server] " + playerId + " captured base at " + base.getX() + "," + base.getY() + " for " + progress.team);
            }
        }
    }

    private String baseKey(Base base) {
        return base.getX() + ":" + base.getY();
    }

    private void broadcastCaptureProgress(Base base, String team, double progress) {
        String message = String.format(Locale.ROOT,
                "{\"type\":\"baseCaptureProgress\",\"baseX\":%d,\"baseY\":%d,\"team\":\"%s\",\"progress\":%.4f}",
                base.getX(), base.getY(), team == null ? "none" : team, progress);
        broadcast.accept(message);
    }

    private String getSingleOccupyingTeam(Rectangle baseBounds) {
        String occupyingTeam = null;
        boolean foundTank = false;

        for (String playerMessage : playerPositions.values()) {
            if (playerMessage == null || !playerMessage.contains("\"type\":\"position\"")) continue;
            if (!combat.canCapture(extractId(playerMessage))) continue;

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
                return null;
            }
        }
        return foundTank ? occupyingTeam : null;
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
}
