package shared.artifact;

import shared.map.MapObjects;

public abstract class Artifact extends MapObjects {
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
}