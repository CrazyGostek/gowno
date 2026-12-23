package lotnisko.model;

/** Ekipa techniczna: nie obsługuje samolotów, tylko jeździ do usterek. */
public class ServiceCar extends Vehicle {
    private Repairable job;

    public ServiceCar(int number, Node home, Point parking) {
        super("T" + number, home, parking);
    }

    public void driveToJob(Repairable job, Route route, Point place) {
        this.job = job;
        drive(route, place, VehicleStatus.DRIVING);
    }

    public Repairable getJob() {
        return job;
    }

    @Override
    public void stop() {
        super.stop();
        job = null;
    }

    @Override
    public String getTypeName() {
        return "Ekipa techniczna";
    }

    @Override
    public boolean canPerform(TaskType type) {
        return false;
    }

    @Override
    protected Point getWorkOffset() {
        return new Point(0, 0);
    }
}
