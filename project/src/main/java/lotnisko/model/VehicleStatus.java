package lotnisko.model;

public enum VehicleStatus {
    IDLE("Wolny"),
    DRIVING("Jedzie do zadania"),
    WAITING_FOR_OPERATOR("Czeka na operatora"),
    WORKING("Pracuje"),
    RETURNING("Wraca do bazy"),
    BROKEN("Usterka");

    private final String label;

    VehicleStatus(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
