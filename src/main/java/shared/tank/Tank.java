package shared.tank;

import java.awt.Color;

public abstract class Tank implements Cloneable {
    private static final double MIN_SPEED = 0.1;

    private String hull;
    private int maxHealth;
    private int size;
    private Treads treads;
    private String cannon;
    private String factoryTeam;
    private Engine engine;
    private TerrainStrategy terrainStrategy = new DefaultTerrainStrategy();

    protected Tank() {
    }

    public int getMaxHealth() { return maxHealth; }
    public int getSize() { return size; }
    public String getHull() { return hull; }
    public Treads getTreads() { return treads; }
    public String getCannon() { return cannon; }
    public abstract String getType();

    public abstract int getWeight();

    public int getMovementSpeed() {
        return engine.calculateSpeed(getWeight());
    }

    public Engine getEngine() { return engine; }

    public TerrainStrategy getTerrainStrategy() { return terrainStrategy; }

    public void setTerrainStrategy(TerrainStrategy terrainStrategy) {
        this.terrainStrategy = terrainStrategy == null ? new DefaultTerrainStrategy() : terrainStrategy;
    }

    public double getCurrentSpeed() {
        return Math.max(MIN_SPEED, terrainStrategy.calculateSpeed(getMovementSpeed()));
    }

    public float getOpacity() {
        return terrainStrategy.getOpacity();
    }

    public void setEngine(Engine engine) {
        if (engine == null) {
            throw new IllegalArgumentException("A tank needs an engine");
        }
        this.engine = engine;
    }

    /** Team identity assigned by the concrete team-specific abstract factory. */
    public String getFactoryTeam() { return factoryTeam; }

    void setFactoryTeam(String team) { this.factoryTeam = team; }

    /** Returns the color associated with the team family that created this tank. */
    public Color getColor() {
        return getColor(factoryTeam);
    }

    void setBody(String hull, int maxHealth, int size) {
        this.hull = hull;
        this.maxHealth = maxHealth;
        this.size = size;
    }

    void setTracks(String name, int length, int width) {
        this.treads = new Treads(name, length, width);
    }

    void setCannon(String cannon) {
        this.cannon = cannon;
    }

    boolean isComplete() {
        return hull != null && treads != null && engine != null && cannon != null;
    }

    public Color getColor(String team) {
        boolean blue = "blue".equals(team);
        return switch (getType()) {
            case "light" -> blue ? new Color(130, 180, 255) : new Color(255, 130, 130);
            case "heavy" -> blue ? new Color(20, 70, 160) : new Color(160, 25, 25);
            default -> blue ? new Color(55, 125, 235) : new Color(235, 75, 75);
        };
    }
    
    @Override
    public Tank clone() {
    try {
        Tank copy = (Tank) super.clone();
        copy.treads = new Treads(this.treads);
        copy.engine = this.engine.copy();

        System.out.printf(
                "Tank cloned:%n" +
                "  Engine original: %s%n" +
                "  Engine copy:     %s%n" +
                "  Same engine:     %s%n" +
                "  Treads original: %s%n" +
                "  Treads copy:     %s%n" +
                "  Same treads:     %s%n",
                identity(this.engine),
                identity(copy.engine),
                this.engine == copy.engine,
                identity(this.treads),
                identity(copy.treads),
                this.treads == copy.treads
        );

        return copy;
    } catch (CloneNotSupportedException e) {
        throw new AssertionError("Tank must support cloning", e);
    }
    }
    
    private static String identity(Object object) {
        return object.getClass().getSimpleName()
                + "@"
                + Integer.toHexString(System.identityHashCode(object));
    }
}
