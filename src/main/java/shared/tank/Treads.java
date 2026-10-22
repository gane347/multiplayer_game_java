package shared.tank;

public class Treads {
    private String name;
    private int length;
    private int width;

    public Treads(String name, int length, int width) {
        this.name = name;
        this.length = length;
        this.width = width;
    }

    public Treads(Treads other) {
        this.name = other.name;
        this.length = other.length;
        this.width = other.width;
    }

    public String getName() {
        return name;
    }

    public int getLength() {
        return length;
    }

    public int getWidth() {
        return width;
    }
}
