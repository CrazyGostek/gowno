package lotnisko.model;

/** Punkt na płycie lotniska (układ współrzędnych mapy 1200 x 700). */
public record Point(double x, double y) {

    public double distanceTo(Point other) {
        return Math.hypot(other.x - x, other.y - y);
    }

    /** Punkt przesunięty w stronę celu o podaną odległość. */
    public Point towards(Point target, double distance) {
        double total = distanceTo(target);
        if (total == 0) {
            return target;
        }
        double k = distance / total;
        return new Point(x + (target.x - x) * k, y + (target.y - y) * k);
    }

    public Point plus(double dx, double dy) {
        return new Point(x + dx, y + dy);
    }

    /** Kąt (w stopniach) od tego punktu do celu; 0 oznacza kierunek w prawo. */
    public double headingTo(Point target) {
        return Math.toDegrees(Math.atan2(target.y - y, target.x - x));
    }
}
