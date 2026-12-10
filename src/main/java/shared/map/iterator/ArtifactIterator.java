package shared.map.iterator;

import java.util.Iterator;
import java.util.Map;

import shared.artifact.Artifact;

public final class ArtifactIterator implements MapObjectIterator {
    private final Iterator<Artifact> artifacts;

    public ArtifactIterator(Map<String, Artifact> artifacts) {
        this.artifacts = artifacts.values().iterator();
    }

    @Override
    public boolean hasNext() {
        return artifacts.hasNext();
    }

    @Override
    public Artifact next() {
        return artifacts.next();
    }
}
