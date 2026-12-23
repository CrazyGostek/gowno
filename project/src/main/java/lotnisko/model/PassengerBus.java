package lotnisko.model;

/** Autobus płytowy dla pasażerów. */
public class PassengerBus extends Vehicle {

    public PassengerBus(int number, Node home, Point parking) {
        super("A" + number, home, parking);
    }

    @Override
    public String getTypeName() {
        return "Autobus";
    }

    @Override
    public boolean canPerform(TaskType type) {
        return type == TaskType.DEBOARDING || type == TaskType.BOARDING;
    }

    @Override
    protected Point getWorkOffset() {
        return new Point(-20, 38);
    }
}
