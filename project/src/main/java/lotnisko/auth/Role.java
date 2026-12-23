package lotnisko.auth;

/** Aktorzy z diagramu przypadków użycia. */
public enum Role {
    COORDINATOR("Koordynator Płyty"),
    OPERATOR("Operator / Technik"),
    SAFETY("Służby Bezpieczeństwa"),
    ENVIRONMENT("Symulator Pogody i Ruchu");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
