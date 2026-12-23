package lotnisko.model;

/** Odladzarka. */
public class DeicingTruck extends Vehicle {

    public DeicingTruck(int number, Node home, Point parking) {
        super("D" + number, home, parking);
    }

    @Override
    public String getTypeName() {
        return "Odladzarka";
    }

    @Override
    public boolean canPerform(TaskType type) {
        return type == TaskType.DEICING;
    }

    @Override
    protected Point getWorkOffset() {
        return new Point(-22, 24);
    }

    /** Opony z kolcami: gołoledź nie spowalnia tego pojazdu. */
    @Override
    public double getSpeed(Weather weather) {
        return super.getSpeed(weather == Weather.ICE ? Weather.CLEAR : weather);
    }
}
