package lotnisko.model;

/** Odcinek drogi serwisowej między dwoma węzłami (krawędź grafu). */
public class Road extends Restrictable {
    private final String name;
    private final Node from;
    private final Node to;
    /** Na drodze jest zagrożenie (np. rozlane paliwo) - pojazdy zwalniają. */
    private boolean hazardous;

    public Road(String name, Node from, Node to) {
        this.name = name;
        this.from = from;
        this.to = to;
    }

    @Override
    public String getName() {
        return name;
    }

    public Node getFrom() {
        return from;
    }

    public Node getTo() {
        return to;
    }

    public double getLength() {
        return from.getPosition().distanceTo(to.getPosition());
    }

    public boolean connects(Node a, Node b) {
        return (from == a && to == b) || (from == b && to == a);
    }

    public Node getOtherEnd(Node node) {
        return node == from ? to : from;
    }

    public boolean touches(Node node) {
        return node == from || node == to;
    }

    public boolean isHazardous() {
        return hazardous;
    }

    public void setHazardous(boolean hazardous) {
        this.hazardous = hazardous;
    }
}
