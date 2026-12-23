package lotnisko.model;

/** Zgłoszenie zagrożenia na drodze serwisowej. Samo nie znika: musi je usunąć ekipa. */
public class Incident implements Repairable {
    private static final double CLEANUP_TIME = 8;

    private final Road road;
    private final String description;
    private double cleanupLeft = CLEANUP_TIME;

    public Incident(Road road, String description) {
        this.road = road;
        this.description = description;
        road.setHazardous(true);
    }

    @Override
    public String getFaultName() {
        return toString();
    }

    @Override
    public boolean needsRepair() {
        return cleanupLeft > 0;
    }

    @Override
    public double getRepairTime() {
        return Math.max(0, cleanupLeft);
    }

    @Override
    public void repair(double minutes) {
        cleanupLeft -= minutes;
    }

    /** Można zamknąć: zagrożenie usunięte, a droga nie jest zablokowana do kontroli. */
    public boolean isFinished() {
        return !needsRepair() && !road.isRestricted();
    }

    public Road getRoad() {
        return road;
    }

    @Override
    public String toString() {
        return description + " - " + road.getName();
    }
}
