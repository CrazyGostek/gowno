package lotnisko.model;

/**
 * Wszystko, co Służby Bezpieczeństwa mogą zamknąć lub wstrzymać:
 * droga, stanowisko, obsługa jednego samolotu albo cała płyta.
 */
public abstract class Restrictable {
    private String reason;
    private double since;

    public abstract String getName();

    public void restrict(String reason, double time) {
        this.reason = reason;
        this.since = time;
    }

    public void release() {
        reason = null;
    }

    public boolean isRestricted() {
        return reason != null;
    }

    public String getReason() {
        return reason;
    }

    public double getRestrictedSince() {
        return since;
    }

    @Override
    public String toString() {
        return getName();
    }
}
