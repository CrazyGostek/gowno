package lotnisko.model;

public enum VehicleStatus {
    IDLE("Wolny"),
    DRIVING("Jedzie do zadania"),
    WORKING("Pracuje"),
    RETURNING("Wraca do bazy");

    private final String label;

    VehicleStatus(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
