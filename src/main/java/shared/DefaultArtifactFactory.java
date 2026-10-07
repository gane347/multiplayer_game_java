package shared;

import java.util.List;

public final class DefaultArtifactFactory implements ArtifactFactory {
    private static final List<String> TYPES = List.of("camouflage", "medicbag", "ammobox");

    @Override
    public Artifact createArtifact(String type, String id, int x, int y) {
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
}