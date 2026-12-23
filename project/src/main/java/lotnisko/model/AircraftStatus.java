package lotnisko.model;

public enum AircraftStatus {
    WAITING_TO_LAND("Czeka na lądowanie"),
    LANDING("Ląduje"),
    TAXIING_IN("Kołuje na stanowisko"),
    AT_STAND("Na stanowisku"),
    PUSHED_BACK("Czeka na kołowanie"),
    TAXIING_OUT("Kołuje do startu"),
    TAKING_OFF("Startuje"),
    DEPARTED("Odleciał");

    private final String label;

    AircraftStatus(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
