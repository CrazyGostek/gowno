package lotnisko.model;

/** Skrzyżowanie lub koniec drogi serwisowej (wierzchołek grafu). */
public class Node {
    private final String name;
    private final Point position;

    public Node(String name, double x, double y) {
        this.name = name;
        this.position = new Point(x, y);
    }

    public String getName() {
        return name;
    }

    public Point getPosition() {
        return position;
    }

    @Override
    public String toString() {
        return name;
    }
}
