package lotnisko.model;

/** Pojedyncze zadanie z planu obsługi samolotu. */
public class ServiceTask {
    private final TaskType type;
    private final Aircraft aircraft;
    private TaskStatus status = TaskStatus.WAITING;
    private Vehicle vehicle;
    private double workDone;
    private double waitingTime;
    private double startTime = -1;

    public ServiceTask(TaskType type, Aircraft aircraft) {
        this.type = type;
        this.aircraft = aircraft;
    }

    /** Zadanie jest gotowe do wysłania pojazdu, gdy zakończono wszystkie poprzednie. */
    public boolean isReady() {
        if (status != TaskStatus.WAITING) {
            return false;
        }
        for (ServiceTask task : aircraft.getPlan().getTasks()) {
            if (type.getRequires().contains(task.type) && !task.isDone()) {
                return false;
            }
        }
        return true;
    }

    public void assign(Vehicle vehicle) {
        this.vehicle = vehicle;
        status = TaskStatus.ASSIGNED;
    }

    public void start(double time) {
        status = TaskStatus.IN_PROGRESS;
        if (startTime < 0) {
            startTime = time;
        }
    }

    /** Wykonuje część pracy; zwraca true, gdy zadanie zostało ukończone. */
    public boolean work(double minutes) {
        workDone += minutes;
        if (workDone >= type.getDuration()) {
            status = TaskStatus.DONE;
            vehicle = null;
            return true;
        }
        return false;
    }

    /** Zadanie wraca do kolejki; wykonana już część pracy nie przepada. */
    public void returnToQueue() {
        vehicle = null;
        status = TaskStatus.WAITING;
    }

    public void addWaiting(double minutes) {
        waitingTime += minutes;
    }

    public boolean isDone() {
        return status == TaskStatus.DONE;
    }

    public double getProgress() {
        return Math.min(1, workDone / type.getDuration());
    }

    public double getRemaining() {
        return Math.max(0, type.getDuration() - workDone);
    }

    public TaskType getType() {
        return type;
    }

    public Aircraft getAircraft() {
        return aircraft;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public double getWaitingTime() {
        return waitingTime;
    }

    public double getStartTime() {
        return startTime;
    }

    @Override
    public String toString() {
        return type + " - " + aircraft.getFlight();
    }
}
