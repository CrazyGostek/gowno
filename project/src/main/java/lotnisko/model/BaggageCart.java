package lotnisko.model;

/** Ciągnik z wózkami bagażowymi. */
public class BaggageCart extends Vehicle {

    public BaggageCart(int number, Node home, Point parking) {
        super("B" + number, home, parking);
    }

    @Override
    public String getTypeName() {
        return "Wózek bagażowy";
    }

    @Override
    public boolean canPerform(TaskType type) {
        return type == TaskType.UNLOADING || type == TaskType.LOADING;
    }

    @Override
    protected Point getWorkOffset() {
        return new Point(20, 38);
    }
}
