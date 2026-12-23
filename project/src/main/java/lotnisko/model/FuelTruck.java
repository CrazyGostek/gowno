package lotnisko.model;

/** Cysterna z paliwem lotniczym. */
public class FuelTruck extends Vehicle {

    public FuelTruck(int number, Node home, Point parking) {
        super("C" + number, home, parking);
    }

    @Override
    public String getTypeName() {
        return "Cysterna";
    }

    @Override
    public boolean canPerform(TaskType type) {
        return type == TaskType.REFUELING;
    }

    @Override
    protected Point getWorkOffset() {
        return new Point(36, 10);
    }

    /** Pojazd z paliwem jeździ wolniej od pozostałych. */
    @Override
    public double getSpeed(Weather weather) {
        return super.getSpeed(weather) * 0.8;
    }
}
