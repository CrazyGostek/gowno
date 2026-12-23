package lotnisko.model;

/** Stanowisko postojowe samolotu. */
public class Stand extends Restrictable {
    private final String name;
    private final Point position;
    private final Node access;
    private Aircraft aircraft;

    public Stand(String name, Point position, Node access) {
        this.name = name;
        this.position = position;
        this.access = access;
    }

    @Override
    public String getName() {
        return "Stanowisko " + name;
    }

    public String getCode() {
        return name;
    }

    public Point getPosition() {
        return position;
    }

    /** Węzeł, z którego pojazdy wjeżdżają na stanowisko. */
    public Node getAccess() {
        return access;
    }

    public Aircraft getAircraft() {
        return aircraft;
    }

    public void setAircraft(Aircraft aircraft) {
        this.aircraft = aircraft;
    }

    public boolean isFree() {
        return aircraft == null && !isRestricted();
    }
}
