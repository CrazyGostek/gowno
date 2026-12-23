package lotnisko.auth;

/** Aktorzy z diagramu przypadków użycia. */
public enum Role {
    COORDINATOR("Koordynator Płyty");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
