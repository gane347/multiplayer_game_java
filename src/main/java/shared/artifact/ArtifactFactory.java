package shared.artifact;

import java.util.List;

public interface ArtifactFactory {

    Artifact createArtifact(String type);

    Artifact createArtifactAt(String type, String id, int x, int y);

    List<String> getArtifactTypes();
}
