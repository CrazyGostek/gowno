package lotnisko.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Pojazd obsługi. Klasy pochodne określają, jakie zadania pojazd wykonuje,
 * gdzie staje przy samolocie i jak znosi pogodę.
 */
public abstract class Vehicle {
    private static final double BASE_SPEED = 120;

    private final String code;
    private final Node home;
    private final Point parking;

    private Point position;
    private double heading = -90;
    private VehicleStatus status = VehicleStatus.IDLE;
    private final Deque<Node> route = new ArrayDeque<>();
    private Node lastNode;
    private Point destination;
    private ServiceTask task;

    private String operator;
    private String fault;
    private double repairTime;
    private boolean underRepair;

    private int completedTasks;
    private int faultCount;
    private double workingTime;

    protected Vehicle(String code, Node home, Point parking) {
        this.code = code;
        this.home = home;
        this.parking = parking;
        this.position = parking;
        this.lastNode = home;
    }

    public abstract String getTypeName();

    public abstract boolean canPerform(TaskType type);

    /** Miejsce pracy względem środka samolotu stojącego dziobem w dół mapy. */
    protected abstract Point getWorkOffset();

    /** Prędkość w jednostkach mapy na minutę. */
    public double getSpeed(Weather weather) {
        return BASE_SPEED * weather.getSpeedFactor();
    }

    public Point getWorkPosition(Aircraft aircraft) {
        Point offset = getWorkOffset();
        return aircraft.getPosition().plus(offset.x(), offset.y());
    }

    // --- jazda ---

    /** Węzeł, od którego należy liczyć nową trasę (najbliższy na kursie). */
    public Node getAnchor() {
        return route.isEmpty() ? lastNode : route.peekFirst();
    }

    public void driveToTask(ServiceTask task, Route newRoute) {
        this.task = task;
        setRoute(newRoute);
        destination = getWorkPosition(task.getAircraft());
        status = VehicleStatus.DRIVING;
    }

    public void driveHome(Route newRoute) {
        setRoute(newRoute);
        destination = parking;
        status = VehicleStatus.RETURNING;
    }

    public void setRoute(Route newRoute) {
        route.clear();
        route.addAll(newRoute.nodes());
    }

    /** Zawraca do węzła, z którego pojazd wyjechał; dalszą trasę trzeba wyznaczyć od nowa. */
    public void turnBack(Node node) {
        route.clear();
        lastNode = node;
    }

    /** Zatrzymuje pojazd w miejscu, w którym jest. */
    public void stop() {
        lastNode = getAnchor();
        route.clear();
        destination = null;
        task = null;
        status = VehicleStatus.IDLE;
    }

    /** Koniec powrotu: pojazd staje na swoim miejscu w bazie. */
    public void park() {
        stop();
        heading = -90;
    }

    /** Przesuwa pojazd po trasie; zwraca true po dotarciu do celu. */
    public boolean move(double distance) {
        while (true) {
            Point target = route.isEmpty() ? destination : route.peekFirst().getPosition();
            double left = position.distanceTo(target);
            if (left > 0.01) {
                heading = position.headingTo(target);
            }
            if (left > distance) {
                position = position.towards(target, distance);
                return false;
            }
            distance -= left;
            position = target;
            if (route.isEmpty()) {
                return true;
            }
            lastNode = route.removeFirst();
        }
    }

    // --- praca ---

    public void startWork() {
        status = VehicleStatus.WORKING;
        heading = -90;
    }

    public void waitForOperator() {
        status = VehicleStatus.WAITING_FOR_OPERATOR;
        heading = -90;
    }

    public void addWorkingTime(double minutes) {
        workingTime += minutes;
    }

    /** Jedzie razem z wypychanym samolotem. */
    public void follow(Aircraft aircraft) {
        position = getWorkPosition(aircraft);
    }

    public void finishTask() {
        completedTasks++;
        stop();
    }

    // --- usterki ---

    /** Zgłoszenie usterki; zwraca przerwane zadanie (lub null). */
    public ServiceTask breakDown(String description, double repairTime) {
        ServiceTask interrupted = task;
        stop();
        fault = description;
        faultCount++;
        this.repairTime = repairTime;
        underRepair = false;
        status = VehicleStatus.BROKEN;
        return interrupted;
    }

    /** Naprawa; technik na miejscu pracuje cztery razy szybciej niż oczekiwanie na serwis. */
    public boolean repair(double minutes) {
        repairTime -= underRepair ? 4 * minutes : minutes;
        if (repairTime > 0) {
            return false;
        }
        fault = null;
        underRepair = false;
        status = VehicleStatus.IDLE;
        return true;
    }

    public void sendTechnician() {
        underRepair = true;
    }

    public boolean isAvailable() {
        return status == VehicleStatus.IDLE || status == VehicleStatus.RETURNING;
    }

    public boolean isBroken() {
        return status == VehicleStatus.BROKEN;
    }

    public boolean isAtHome() {
        return position.distanceTo(parking) < 1;
    }

    /** Liczba minut do końca naprawy przy obecnym tempie. */
    public double getRepairTime() {
        return underRepair ? repairTime / 4 : repairTime;
    }

    public boolean isUnderRepair() {
        return underRepair;
    }

    public String getCode() {
        return code;
    }

    public Node getHome() {
        return home;
    }

    public Point getPosition() {
        return position;
    }

    public double getHeading() {
        return heading;
    }

    public VehicleStatus getStatus() {
        return status;
    }

    public List<Node> getRoute() {
        return new ArrayList<>(route);
    }

    public Point getDestination() {
        return destination;
    }

    public ServiceTask getTask() {
        return task;
    }

    public String getOperator() {
        return operator;
    }

    public void setOperator(String operator) {
        this.operator = operator;
    }

    public String getFault() {
        return fault;
    }

    public int getCompletedTasks() {
        return completedTasks;
    }

    public int getFaultCount() {
        return faultCount;
    }

    public double getWorkingTime() {
        return workingTime;
    }

    @Override
    public String toString() {
        return code + " " + getTypeName();
    }
}
