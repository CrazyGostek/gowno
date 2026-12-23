package lotnisko.simulation;

/** Na co czeka zadanie, które mogłoby być już wykonywane. */
public enum DelayCause {
    NO_PLAN("Brak planu obsługi"),
    NO_VEHICLE("Brak wolnego pojazdu"),
    NO_ROUTE("Brak przejazdu"),
    NOT_DISPATCHED("Czeka na wysłanie"),
    DRIVING("Dojazd pojazdu"),
    NO_OPERATOR("Czeka na operatora"),
    WEATHER("Pogoda"),
    SAFETY("Względy bezpieczeństwa"),
    TAXIWAY("Zajęta droga kołowania");

    private final String label;

    DelayCause(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
