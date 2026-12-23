package lotnisko.simulation;

/** Pojazdu nie można wysłać; komunikat wyjaśnia dlaczego. */
public class DispatchException extends Exception {
    private final DelayCause delayCause;

    public DispatchException(DelayCause delayCause, String message) {
        super(message);
        this.delayCause = delayCause;
    }

    public DelayCause getDelayCause() {
        return delayCause;
    }
}
