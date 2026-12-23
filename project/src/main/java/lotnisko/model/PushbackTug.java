package lotnisko.model;

/** Ciągnik wypychający samolot ze stanowiska. */
public class PushbackTug extends Vehicle {

    public PushbackTug(int number, Node home, Point parking) {
        super("W" + number, home, parking);
    }

    @Override
    public String getTypeName() {
        return "Wypychacz";
    }

    @Override
    public boolean canPerform(TaskType type) {
        return type == TaskType.PUSHBACK;
    }

    @Override
    protected Point getWorkOffset() {
        return new Point(0, 57);
    }
}
