package lotnisko.model;

/** Zgłoszenie zagrożenia na drodze serwisowej, którym zajmują się Służby Bezpieczeństwa. */
public class Incident {
    private static final double CLEANUP_TIME = 8;
    private static final double EXPIRY_TIME = 45;

    private final Road road;
    private final String description;
    private final double reportedAt;
    private double cleanupLeft = CLEANUP_TIME;
    private double age;

    public Incident(Road road, String description, double reportedAt) {
        this.road = road;
        this.description = description;
        this.reportedAt = reportedAt;
        road.setHazardous(true);
    }

    /** Sprzątanie trwa tylko przy zablokowanej drodze. */
    public void update(double minutes) {
        age += minutes;
        if (road.isRestricted()) {
            cleanupLeft -= minutes;
        }
    }

    public boolean isCleaned() {
        return cleanupLeft <= 0;
    }

    /** Można zamknąć: droga posprzątana i otwarta albo zagrożenie samo ustąpiło. */
    public boolean isFinished() {
        return !road.isRestricted() && (isCleaned() || age > EXPIRY_TIME);
    }

    public Road getRoad() {
        return road;
    }

    public double getCleanupLeft() {
        return Math.max(0, cleanupLeft);
    }

    public double getReportedAt() {
        return reportedAt;
    }

    @Override
    public String toString() {
        return description + " - " + road.getName();
    }
}
