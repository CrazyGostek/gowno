package lotnisko.model;

public enum TaskStatus {
    WAITING("Oczekuje"),
    ASSIGNED("Pojazd w drodze"),
    IN_PROGRESS("W trakcie"),
    DONE("Zakończone");

    private final String label;

    TaskStatus(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
