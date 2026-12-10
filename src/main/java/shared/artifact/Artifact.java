package shared.artifact;

import shared.map.MapObject;
import shared.map.visitor.MapObjectVisitor;

public abstract class Artifact extends MapObject {
    public static final int SIZE = 20;

    private final String id;

    protected Artifact(String id, int x, int y) {
        super(x, y, SIZE, SIZE);
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public abstract String getType();

    @Override
    public void accept(MapObjectVisitor visitor) {
        visitor.visitArtifact(this);
    }
}
