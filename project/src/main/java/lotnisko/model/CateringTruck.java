package lotnisko.model;

/** Samochód cateringowy. */
public class CateringTruck extends Vehicle {

    public CateringTruck(int number, Node home, Point parking) {
        super("K" + number, home, parking);
    }

    @Override
    public String getTypeName() {
        return "Catering";
    }

    @Override
    public boolean canPerform(TaskType type) {
        return type == TaskType.CATERING;
    }

    @Override
    protected Point getWorkOffset() {
        return new Point(-36, 10);
    }
}
