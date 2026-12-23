package lotnisko.model;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Samolot. Jako {@link Restrictable} może mieć wstrzymaną obsługę. */
public class Aircraft extends Restrictable {
    private final String flight;
    private final String model;
    private AircraftStatus status = AircraftStatus.WAITING_TO_LAND;
    private Stand stand;
    private ServicePlan plan;
    private Point position = new Point(-80, AirportMap.RUNWAY_Y);
    private double heading;
    private final Deque<Point> path = new ArrayDeque<>();
    private double arrivalTime;
    private double scheduledDeparture;
    private int priority;

    public Aircraft(String flight, String model) {
        this.flight = flight;
        this.model = model;
    }

    @Override
    public String getName() {
        return "Obsługa " + flight;
    }

    public void setPath(Point... points) {
        path.clear();
        path.addAll(List.of(points));
    }

    /** Przesuwa samolot po ścieżce; zwraca true po dotarciu do jej końca. */
    public boolean move(double distance) {
        while (!path.isEmpty()) {
            Point target = path.peekFirst();
            double left = position.distanceTo(target);
            if (left > 0) {
                heading = position.headingTo(target);
            }
            if (left > distance) {
                position = position.towards(target, distance);
                return false;
            }
            distance -= left;
            position = target;
            path.removeFirst();
        }
        return true;
    }

    /** Samolot stoi już na stanowisku (początek obsługi). */
    public void parkAtStand(double time, double turnaround) {
        status = AircraftStatus.AT_STAND;
        position = stand.getPosition();
        heading = 90;
        path.clear();
        arrivalTime = time;
        scheduledDeparture = time + turnaround;
    }

    /** Wypychanie: samolot cofa się ze stanowiska na drogę kołowania. */
    public void pushBack(double progress) {
        Point start = stand.getPosition();
        position = new Point(start.x(), start.y() + (AirportMap.TAXIWAY_OUT_Y - start.y()) * progress);
    }

    /** Przewidywane opóźnienie odlotu w minutach. */
    public double getExpectedDelay(double time) {
        if (status != AircraftStatus.AT_STAND) {
            return 0;
        }
        double remaining = plan == null ? 0 : plan.getRemainingTime();
        return Math.max(0, time + remaining - scheduledDeparture);
    }

    public int getPathLength() {
        return path.size();
    }

    public boolean isAtStand() {
        return status == AircraftStatus.AT_STAND;
    }

    public String getFlight() {
        return flight;
    }

    public String getModel() {
        return model;
    }

    public AircraftStatus getStatus() {
        return status;
    }

    public void setStatus(AircraftStatus status) {
        this.status = status;
    }

    public Stand getStand() {
        return stand;
    }

    public void setStand(Stand stand) {
        this.stand = stand;
    }

    public ServicePlan getPlan() {
        return plan;
    }

    public void setPlan(ServicePlan plan) {
        this.plan = plan;
    }

    public Point getPosition() {
        return position;
    }

    public double getHeading() {
        return heading;
    }

    public double getArrivalTime() {
        return arrivalTime;
    }

    public double getScheduledDeparture() {
        return scheduledDeparture;
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    @Override
    public String toString() {
        return flight + (stand == null ? "" : " (" + stand.getCode() + ")");
    }
}
