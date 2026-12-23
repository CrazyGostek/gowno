package lotnisko.simulation;

import lotnisko.model.*;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Wspólny stan lotniska. Wszystkie okna (aktorzy) działają na tym samym obiekcie,
 * dlatego blokada założona przez jedną osobę jest od razu widoczna u pozostałych.
 */
public class Simulation {
    private static final double MAX_STEP = 0.05;
    private static final double RUNWAY_SPEED = 450;
    private static final double TAXI_SPEED = 200;
    /** Planowany czas od zatrzymania na stanowisku do odlotu. */
    private static final double TURNAROUND = 55;
    private static final double REPAIR_TIME = 25;
    private static final int MAX_EVENTS = 200;

    private final AirportMap map = new AirportMap();
    private final List<Aircraft> aircraft = new ArrayList<>();
    private final List<Vehicle> vehicles = new ArrayList<>();
    private final List<Incident> incidents = new ArrayList<>();
    private final List<SimulationEvent> events = new ArrayList<>();
    private final List<SimulationListener> listeners = new ArrayList<>();
    private final Statistics statistics = new Statistics();
    private final Scheduler scheduler = new Scheduler(this);
    private final EnvironmentSimulator environment;

    private double time = 6 * 60;
    private double speed = 1;
    private boolean paused;
    private boolean autoPlanning = true;
    private boolean autoDispatch = true;

    public Simulation() {
        this(new Random());
    }

    /** Generator z ustalonym ziarnem daje powtarzalny przebieg (przydatne w testach). */
    public Simulation(Random random) {
        environment = new EnvironmentSimulator(this, random);
        createVehicles();
    }

    private void createVehicles() {
        Node depot = map.getDepot();
        Node bay = map.getSortingBay();
        Node fuel = map.getFuelBase();
        for (int i = 0; i < 3; i++) {
            vehicles.add(new PassengerBus(i + 1, depot, new Point(60 + 30 * i, 590)));
        }
        for (int i = 0; i < 2; i++) {
            vehicles.add(new PushbackTug(i + 1, depot, new Point(150 + 30 * i, 590)));
            vehicles.add(new DeicingTruck(i + 1, depot, new Point(60 + 30 * i, 626)));
            vehicles.add(new FuelTruck(i + 1, fuel, new Point(1050 + 40 * i, 595)));
            vehicles.add(new CateringTruck(i + 1, bay, new Point(645 + 30 * i, 532)));
        }
        for (int i = 0; i < 3; i++) {
            vehicles.add(new BaggageCart(i + 1, bay, new Point(525 + 30 * i, 532)));
        }
    }

    /** Ustawia kilka samolotów na płycie, żeby symulacja nie startowała pusta. */
    public void populate() {
        int[] stands = {1, 3, 4};
        for (int i = 0; i < stands.length; i++) {
            Aircraft plane = environment.createAircraft();
            Stand stand = map.getStands().get(stands[i]);
            plane.setStand(stand);
            stand.setAircraft(plane);
            aircraft.add(plane);
            statistics.countArrival();
            parkAircraft(plane, TURNAROUND + 8 * i);
        }
    }

    // --- upływ czasu ---

    /** Upływ czasu rzeczywistego przeliczony na minuty symulacji. */
    public void tick(double minutes) {
        if (!paused) {
            step(minutes * speed);
        }
    }

    public void step(double minutes) {
        while (minutes > 1e-9) {
            double dt = Math.min(MAX_STEP, minutes);
            minutes -= dt;
            time += dt;
            environment.update(dt);
            updateIncidents(dt);
            updateAircraft(dt);
            if (autoDispatch) {
                scheduler.dispatchAll();
            }
            updateVehicles(dt);
            measureWaiting(dt);
        }
    }

    private void updateIncidents(double dt) {
        for (Incident incident : List.copyOf(incidents)) {
            boolean wasCleaned = incident.isCleaned();
            incident.update(dt);
            if (incident.isCleaned() && !wasCleaned) {
                log(EventLevel.INFO, incident.getRoad().getName() + ": posprzątano, można skontrolować i otworzyć");
            }
            if (incident.isFinished()) {
                incidents.remove(incident);
                incident.getRoad().setHazardous(false);
                log(EventLevel.INFO, "Zamknięto zgłoszenie: " + incident);
            }
        }
    }

    private void updateAircraft(double dt) {
        for (Aircraft plane : List.copyOf(aircraft)) {
            switch (plane.getStatus()) {
                case WAITING_TO_LAND -> tryToLand(plane);
                case LANDING -> {
                    if (plane.move(RUNWAY_SPEED * dt)) {
                        Point stand = plane.getStand().getPosition();
                        plane.setStatus(AircraftStatus.TAXIING_IN);
                        plane.setPath(new Point(AirportMap.EXIT_X, AirportMap.TAXIWAY_IN_Y),
                                new Point(stand.x(), AirportMap.TAXIWAY_IN_Y), stand);
                    }
                }
                case TAXIING_IN -> {
                    // przed zablokowanym stanowiskiem lub zagrożeniem samolot czeka na drodze kołowania
                    boolean mustWait = plane.getPathLength() == 1 && (plane.getStand().isRestricted()
                            || AirportMap.isBeforeCrossing(plane.getPosition())
                            && !map.isCrossingOpen(plane.getStand()));
                    if (!mustWait && plane.move(TAXI_SPEED * dt)) {
                        parkAircraft(plane, TURNAROUND);
                    }
                }
                case PUSHED_BACK -> tryToTaxiOut(plane);
                case TAXIING_OUT -> {
                    if (plane.move(TAXI_SPEED * dt) && isRunwayFree()) {
                        plane.setStatus(AircraftStatus.TAKING_OFF);
                        plane.setPath(new Point(AirportMap.ENTRY_X, AirportMap.RUNWAY_Y),
                                new Point(AirportMap.WIDTH + 120, AirportMap.RUNWAY_Y));
                    }
                }
                case TAKING_OFF -> {
                    if (plane.move(RUNWAY_SPEED * dt)) {
                        plane.setStatus(AircraftStatus.DEPARTED);
                        aircraft.remove(plane);
                    }
                }
                case AT_STAND, DEPARTED -> {
                    // na stanowisku samolot obsługują pojazdy
                }
            }
        }
    }

    private void tryToLand(Aircraft plane) {
        if (!isRunwayFree()) {
            return;
        }
        for (Stand stand : map.getStands()) {
            if (stand.isFree() && map.isCrossingOpen(stand)) {
                stand.setAircraft(plane);
                plane.setStand(stand);
                plane.setStatus(AircraftStatus.LANDING);
                plane.setPath(new Point(AirportMap.EXIT_X, AirportMap.RUNWAY_Y));
                log(EventLevel.INFO, plane.getFlight() + " ląduje, przydzielono " + stand.getCode());
                return;
            }
        }
    }

    private boolean isRunwayFree() {
        return countAircraft(AircraftStatus.LANDING) == 0 && countAircraft(AircraftStatus.TAKING_OFF) == 0;
    }

    private void parkAircraft(Aircraft plane, double turnaround) {
        plane.parkAtStand(time, turnaround);
        if (autoPlanning) {
            createDefaultPlan(plane);
        } else {
            log(EventLevel.WARNING, plane + " czeka na plan obsługi");
        }
    }

    private void tryToTaxiOut(Aircraft plane) {
        for (Aircraft other : aircraft) {
            boolean onTheLeft = other.getPosition().x() < plane.getPosition().x();
            if (other.getStatus() == AircraftStatus.TAXIING_OUT
                    || onTheLeft && other.getStatus() == AircraftStatus.PUSHED_BACK
                    || onTheLeft && isBeingPushed(other)) {
                return;
            }
        }
        plane.setStatus(AircraftStatus.TAXIING_OUT);
        plane.setPath(new Point(AirportMap.ENTRY_X, AirportMap.TAXIWAY_OUT_Y),
                new Point(AirportMap.ENTRY_X, AirportMap.TAXIWAY_IN_Y));
        plane.getStand().setAircraft(null);
    }

    private boolean isBeingPushed(Aircraft plane) {
        return plane.isAtStand() && plane.getPlan() != null
                && plane.getPlan().find(TaskType.PUSHBACK).getProgress() > 0;
    }

    private void updateVehicles(double dt) {
        Weather weather = environment.getWeather();
        for (Vehicle vehicle : vehicles) {
            switch (vehicle.getStatus()) {
                case IDLE -> scheduler.sendHome(vehicle);
                case DRIVING -> {
                    if (vehicle.move(vehicle.getSpeed(weather) * dt)) {
                        if (vehicle.getOperator() == null) {
                            beginWork(vehicle);
                        } else {
                            vehicle.waitForOperator();
                        }
                    }
                }
                case RETURNING -> {
                    if (vehicle.move(vehicle.getSpeed(weather) * dt)) {
                        vehicle.park();
                    }
                }
                case WORKING -> work(vehicle, dt);
                case BROKEN -> {
                    if (vehicle.repair(dt)) {
                        log(EventLevel.INFO, vehicle + " naprawiony, wraca do pracy");
                    }
                }
                case WAITING_FOR_OPERATOR -> {
                    if (vehicle.getOperator() == null) {
                        beginWork(vehicle);
                    }
                }
            }
        }
    }

    private void beginWork(Vehicle vehicle) {
        vehicle.startWork();
        vehicle.getTask().start(time);
    }

    private void work(Vehicle vehicle, double dt) {
        ServiceTask task = vehicle.getTask();
        if (getHaltCause(task) != null) {
            return;
        }
        Aircraft plane = task.getAircraft();
        vehicle.addWorkingTime(dt);
        boolean finished = task.work(dt);
        if (task.getType() == TaskType.PUSHBACK) {
            plane.pushBack(task.getProgress());
            vehicle.follow(plane);
        }
        if (finished) {
            statistics.recordTask(task, time);
            vehicle.finishTask();
            if (task.getType() == TaskType.PUSHBACK) {
                plane.setStatus(AircraftStatus.PUSHED_BACK);
                statistics.recordDeparture(plane, time);
                log(EventLevel.INFO, plane.getFlight() + " gotowy do odlotu, opóźnienie "
                        + Math.round(Math.max(0, time - plane.getScheduledDeparture())) + " min");
            }
        }
    }

    /** Powód, dla którego praca przy samolocie musi stać; null oznacza, że wolno pracować. */
    public DelayCause getHaltCause(ServiceTask task) {
        Aircraft plane = task.getAircraft();
        if (map.getApron().isRestricted() || plane.isRestricted() || plane.getStand().isRestricted()) {
            return DelayCause.SAFETY;
        }
        if (environment.getWeather().stopsRampWork()) {
            return DelayCause.WEATHER;
        }
        if (task.getType() == TaskType.PUSHBACK && !AirportMap.isBeforeCrossing(plane.getPosition())
                && !map.isCrossingOpen(plane.getStand())) {
            return DelayCause.NO_ROUTE;
        }
        if (task.getType() == TaskType.PUSHBACK && task.getProgress() == 0 && isTaxiwayBusy(plane)) {
            return DelayCause.TAXIWAY;
        }
        return null;
    }

    private boolean isTaxiwayBusy(Aircraft plane) {
        double x = plane.getStand().getPosition().x();
        for (Aircraft other : aircraft) {
            if (other.getStatus() == AircraftStatus.TAXIING_OUT && other.getPosition().x() > x - 90
                    && other.getPosition().y() > AirportMap.TAXIWAY_IN_Y + 1) {
                return true;
            }
        }
        return false;
    }

    private void measureWaiting(double dt) {
        for (Aircraft plane : aircraft) {
            if (plane.isAtStand() && plane.getPlan() == null) {
                statistics.addLostTime(DelayCause.NO_PLAN, dt);
            }
        }
        for (ServiceTask task : scheduler.getQueue()) {
            task.addWaiting(dt);
            statistics.addLostTime(scheduler.getWaitingCause(task), dt);
        }
        for (ServiceTask task : scheduler.getActiveTasks()) {
            DelayCause cause = switch (task.getVehicle().getStatus()) {
                case DRIVING -> DelayCause.DRIVING;
                case WAITING_FOR_OPERATOR -> DelayCause.NO_OPERATOR;
                default -> getHaltCause(task);
            };
            if (cause != null) {
                statistics.addLostTime(cause, dt);
                if (task.getStatus() == TaskStatus.ASSIGNED) {
                    task.addWaiting(dt);
                }
            }
        }
    }

    // --- Koordynator Płyty ---

    /** Tworzy plan obsługi; kolejność i zależności zadań wyznacza {@link ServicePlan}. */
    public void createPlan(Aircraft plane, Collection<TaskType> types) {
        if (!plane.isAtStand() || plane.getPlan() != null) {
            throw new IllegalStateException("Nie można utworzyć planu dla " + plane);
        }
        Set<TaskType> selected = EnumSet.of(TaskType.PUSHBACK);
        selected.addAll(types);
        if (environment.getWeather().requiresDeicing()) {
            selected.add(TaskType.DEICING);
        }
        plane.setPlan(new ServicePlan(plane, selected));
        log(EventLevel.INFO, "Utworzono plan obsługi " + plane + ", zadań: " + selected.size());
    }

    private void createDefaultPlan(Aircraft plane) {
        createPlan(plane, EnumSet.complementOf(EnumSet.of(TaskType.DEICING)));
    }

    public void raisePriority(Aircraft plane) {
        plane.setPriority(plane.getPriority() + 1);
        scheduler.replan("priorytet dla " + plane.getFlight());
    }

    // --- Operator / Technik ---

    /** Operator przejmuje pojazd: odtąd to on rozpoczyna zadania tego pojazdu. */
    public void takeOver(Vehicle vehicle, String operator) {
        if (vehicle.getOperator() != null) {
            throw new IllegalStateException(vehicle + " ma już operatora");
        }
        vehicle.setOperator(operator);
        log(EventLevel.INFO, operator + " przejmuje pojazd " + vehicle);
    }

    public void giveBack(Vehicle vehicle) {
        log(EventLevel.INFO, vehicle.getOperator() + " oddaje pojazd " + vehicle);
        vehicle.setOperator(null);
    }

    public void startTask(Vehicle vehicle) {
        if (vehicle.getStatus() != VehicleStatus.WAITING_FOR_OPERATOR) {
            throw new IllegalStateException(vehicle + " nie czeka na rozpoczęcie zadania");
        }
        beginWork(vehicle);
        log(EventLevel.INFO, vehicle.getOperator() + " rozpoczyna: " + vehicle.getTask());
    }

    /** Zgłoszenie usterki: zadanie wraca do kolejki, a kolejka jest przeplanowana. */
    public void reportFault(Vehicle vehicle, String description) {
        if (vehicle.isBroken()) {
            return;
        }
        ServiceTask interrupted = vehicle.breakDown(description, REPAIR_TIME);
        if (interrupted != null) {
            interrupted.returnToQueue();
        }
        statistics.countFault();
        log(EventLevel.WARNING, "Usterka: " + vehicle + " - " + description);
        scheduler.replan("usterka " + vehicle.getCode());
    }

    public void sendTechnician(Vehicle vehicle) {
        vehicle.sendTechnician();
        log(EventLevel.INFO, "Technik naprawia " + vehicle);
    }

    // --- Służby Bezpieczeństwa ---

    /** Blokada drogi lub stanowiska albo wstrzymanie obsługi. */
    public void restrict(Restrictable target, String reason) {
        if (target.isRestricted()) {
            return;
        }
        target.restrict(reason, time);
        statistics.recordRestriction(reason);
        log(EventLevel.ALARM, "Wstrzymano: " + target.getName() + " - " + reason);
        scheduler.replan("blokada");
    }

    /** Wznowienie po kontroli. */
    public void release(Restrictable target) {
        if (!target.isRestricted()) {
            return;
        }
        statistics.addSuspensionTime(time - target.getRestrictedSince());
        target.release();
        log(EventLevel.INFO, "Wznowiono po kontroli: " + target.getName());
        scheduler.replan("wznowienie");
    }

    public List<Restrictable> getRestricted() {
        List<Restrictable> all = new ArrayList<>();
        all.add(map.getApron());
        all.addAll(map.getStands());
        all.addAll(aircraft);
        all.addAll(map.getRoads());
        all.removeIf(item -> !item.isRestricted());
        all.sort(Comparator.comparing(Restrictable::getRestrictedSince));
        return all;
    }

    /** Zagrożenie zamyka drogę, a kolejka jest przeplanowana; jedna droga może mieć tylko jedno otwarte zgłoszenie. */
    public boolean reportIncident(Road road, String description) {
        if (road.isHazardous()) {
            return false;
        }
        incidents.add(new Incident(road, description, time));
        statistics.countIncident();
        log(EventLevel.WARNING, "Zagrożenie: " + description + " - " + road.getName());
        scheduler.replan("zagrożenie");
        return true;
    }

    // --- Symulator Pogody i Ruchu ---

    void onWeatherChanged(Weather old, Weather current) {
        log(current.isAlarm() ? EventLevel.ALARM : EventLevel.INFO, "Zmiana pogody: " + current);
        for (Aircraft plane : aircraft) {
            if (plane.isAtStand() && plane.getPlan() != null) {
                if (current.requiresDeicing() && plane.getPlan().addDeicing()) {
                    log(EventLevel.INFO, "Dodano odladzanie: " + plane);
                } else if (old.requiresDeicing()) {
                    plane.getPlan().removeDeicing();
                }
            }
        }
        scheduler.replan("pogoda");
    }

    void addAircraft(Aircraft plane) {
        aircraft.add(plane);
        statistics.countArrival();
        log(EventLevel.INFO, plane.getFlight() + " zgłasza się do lądowania");
    }

    public int countAircraft(AircraftStatus status) {
        int count = 0;
        for (Aircraft plane : aircraft) {
            if (plane.getStatus() == status) {
                count++;
            }
        }
        return count;
    }

    // --- dziennik zdarzeń i obserwatorzy ---

    void log(EventLevel level, String message) {
        SimulationEvent event = new SimulationEvent(time, level, message);
        events.add(0, event);
        if (events.size() > MAX_EVENTS) {
            events.remove(events.size() - 1);
        }
        for (SimulationListener listener : List.copyOf(listeners)) {
            listener.onEvent(event);
        }
    }

    public void addListener(SimulationListener listener) {
        listeners.add(listener);
    }

    public void removeListener(SimulationListener listener) {
        listeners.remove(listener);
    }

    public static String formatTime(double minutes) {
        int total = (int) minutes;
        return String.format("%02d:%02d", total / 60 % 24, total % 60);
    }

    // --- odczyt stanu ---

    public AirportMap getMap() {
        return map;
    }

    public List<Aircraft> getAircraft() {
        return Collections.unmodifiableList(aircraft);
    }

    public List<Vehicle> getVehicles() {
        return Collections.unmodifiableList(vehicles);
    }

    public List<Incident> getIncidents() {
        return Collections.unmodifiableList(incidents);
    }

    /** Zdarzenia od najnowszego. */
    public List<SimulationEvent> getEvents() {
        return Collections.unmodifiableList(events);
    }

    public Statistics getStatistics() {
        return statistics;
    }

    public Scheduler getScheduler() {
        return scheduler;
    }

    public EnvironmentSimulator getEnvironment() {
        return environment;
    }

    public double getTime() {
        return time;
    }

    public double getSpeed() {
        return speed;
    }

    public void setSpeed(double speed) {
        this.speed = speed;
    }

    public boolean isPaused() {
        return paused;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    public boolean isAutoPlanning() {
        return autoPlanning;
    }

    public void setAutoPlanning(boolean autoPlanning) {
        this.autoPlanning = autoPlanning;
        if (autoPlanning) {
            // samoloty, które czekały na decyzję koordynatora
            for (Aircraft plane : aircraft) {
                if (plane.isAtStand() && plane.getPlan() == null) {
                    createDefaultPlan(plane);
                }
            }
        }
    }

    public boolean isAutoDispatch() {
        return autoDispatch;
    }

    public void setAutoDispatch(boolean autoDispatch) {
        this.autoDispatch = autoDispatch;
    }
}
