package shared.artifact;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import shared.map.iterator.ArtifactIterator;
import shared.map.iterator.MapObjectCollection;

public final class ArtifactCollection implements MapObjectCollection {
    private final Map<String, Artifact> artifacts = new ConcurrentHashMap<>();

    public void add(Artifact artifact) {
        artifacts.put(artifact.getId(), artifact);
    }

    public void remove(String id) {
        artifacts.remove(id);
    }

    @Override
    public ArtifactIterator createIterator() {
        return new ArtifactIterator(artifacts);
    }
}
