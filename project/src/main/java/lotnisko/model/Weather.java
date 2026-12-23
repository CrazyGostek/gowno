package lotnisko.model;

/** Stan pogody i jego wpływ na pracę płyty. */
public enum Weather {
    CLEAR("Pogodnie", 1.0),
    RAIN("Deszcz", 0.8),
    STORM("Burza", 0.7),
    ICE("Gołoledź", 0.5);

    private final String label;
    private final double speedFactor;

    Weather(String label, double speedFactor) {
        this.label = label;
        this.speedFactor = speedFactor;
    }

    public double getSpeedFactor() {
        return speedFactor;
    }

    /** Podczas burzy (wyładowania) nie wolno pracować przy samolotach. */
    public boolean stopsRampWork() {
        return this == STORM;
    }

    public boolean requiresDeicing() {
        return this == ICE;
    }

    public boolean isAlarm() {
        return this == STORM || this == ICE;
    }

    @Override
    public String toString() {
        return label;
    }
}
