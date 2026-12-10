package shared.artifact;

import java.awt.Rectangle;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

import shared.map.AbstractMap;
import shared.map.GameMapFactory;
import shared.map.MapObject;

public final class DefaultArtifactFactory implements ArtifactFactory {
    private static final List<String> TYPES = List.of("camouflage", "medicbag", "ammobox");
    private static final int MAP_WIDTH = 800;
    private static final int MAP_HEIGHT = 600;
    private static final int SPAWN_ATTEMPTS = 100;

    private final AbstractMap map;
    private final Random random = new Random();
    private final AtomicInteger nextId = new AtomicInteger(1);

    public DefaultArtifactFactory() {
        this(GameMapFactory.create());
    }

    public DefaultArtifactFactory(AbstractMap map) {
        this.map = map;
    }

    @Override
    public Artifact createArtifact(String type) {
        Rectangle spot = findFreeSpot();
        return createArtifactAt(type, "a" + nextId.getAndIncrement(), spot.x, spot.y);
    }

    @Override
    public Artifact createArtifactAt(String type, String id, int x, int y) {
        return switch (type) {
            case "camouflage" -> new Camouflage(id, x, y);
            case "medicbag" -> new MedicBag(id, x, y);
            case "ammobox" -> new AmmoBox(id, x, y);
            default -> throw new IllegalArgumentException("Unknown artifact type: " + type);
        };
    }

    @Override
    public List<String> getArtifactTypes() {
        return TYPES;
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
        throw new IllegalStateException("No free spot found for an artifact");
    }

    private boolean isFree(Rectangle candidate) {
        for (MapObject object : map.getObjects()) {
            Rectangle bounds = new Rectangle(object.getX(), object.getY(), object.getWidth(), object.getHeight());
            if (candidate.intersects(bounds)) {
                return false;
            }
        }
        return true;
    }
}
