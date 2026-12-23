package lotnisko.simulation;

import lotnisko.model.Aircraft;
import lotnisko.model.Road;
import lotnisko.model.Route;
import lotnisko.model.ServiceTask;
import lotnisko.model.TaskStatus;
import lotnisko.model.Vehicle;
import lotnisko.model.VehicleStatus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Kolejka zadań: wysyłanie pojazdów i dynamiczne przeplanowanie. */
public class Scheduler {
    private static final Comparator<ServiceTask> QUEUE_ORDER = Comparator
            .comparing((ServiceTask t) -> -t.getAircraft().getPriority())
            .thenComparing(t -> t.getAircraft().getScheduledDeparture())
            .thenComparing(ServiceTask::getType);

    private final Simulation simulation;

    Scheduler(Simulation simulation) {
        this.simulation = simulation;
    }

    /** Zadania gotowe do wysłania pojazdu, od najpilniejszego. */
    public List<ServiceTask> getQueue() {
        List<ServiceTask> queue = new ArrayList<>();
        for (Aircraft aircraft : simulation.getAircraft()) {
            if (aircraft.isAtStand() && aircraft.getPlan() != null) {
                for (ServiceTask task : aircraft.getPlan().getTasks()) {
                    if (task.isReady()) {
                        queue.add(task);
                    }
                }
            }
        }
        queue.sort(QUEUE_ORDER);
        return queue;
    }

    /**
     * Sprawdza, czy pojazd może teraz pojechać do zadania, i wyznacza trasę.
     * Zawiera sprawdzenie przejezdności dróg.
     */
    public Route checkDispatch(ServiceTask task, Vehicle vehicle) throws DispatchException {
        if (!task.isReady()) {
            throw new DispatchException(DelayCause.NO_VEHICLE, "To zadanie nie czeka już na pojazd.");
        }
        if (!vehicle.canPerform(task.getType())) {
            throw new DispatchException(DelayCause.NO_VEHICLE, vehicle + " nie wykonuje takich zadań.");
        }
        if (!vehicle.isAvailable()) {
            throw new DispatchException(DelayCause.NO_VEHICLE, vehicle + " jest zajęty: " + vehicle.getStatus() + ".");
        }
        DelayCause halt = simulation.getHaltCause(task);
        if (halt != null) {
            throw new DispatchException(halt, "Obsługa jest wstrzymana: " + halt + ".");
        }
        return findRoute(task, vehicle).orElseThrow(() ->
                new DispatchException(DelayCause.NO_ROUTE, "Brak przejezdnej trasy do samolotu."));
    }

    private Optional<Route> findRoute(ServiceTask task, Vehicle vehicle) {
        return simulation.getMap().findRoute(vehicle.getAnchor(), task.getAircraft().getStand().getAccess());
    }

    /** Wysyła pojazd wyznaczoną trasą. */
    public void dispatch(ServiceTask task, Vehicle vehicle) throws DispatchException {
        Route route = checkDispatch(task, vehicle);
        task.assign(vehicle);
        vehicle.driveToTask(task, route);
        simulation.getStatistics().countDispatch();
    }

    /** Wysyła najbliższe wolne pojazdy do kolejnych zadań z kolejki. */
    void dispatchAll() {
        for (ServiceTask task : getQueue()) {
            Vehicle best = null;
            double bestLength = Double.MAX_VALUE;
            for (Vehicle vehicle : simulation.getVehicles()) {
                try {
                    double length = checkDispatch(task, vehicle).length();
                    if (length < bestLength) {
                        best = vehicle;
                        bestLength = length;
                    }
                } catch (DispatchException e) {
                    // ten pojazd nie może teraz pojechać - sprawdzamy następny
                }
            }
            if (best != null) {
                try {
                    dispatch(task, best);
                } catch (DispatchException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
    }

    /** Dlaczego zadanie z kolejki nadal czeka. */
    public DelayCause getWaitingCause(ServiceTask task) {
        DelayCause halt = simulation.getHaltCause(task);
        if (halt != null) {
            return halt;
        }
        boolean anyAvailable = false;
        for (Vehicle vehicle : simulation.getVehicles()) {
            if (vehicle.canPerform(task.getType()) && vehicle.isAvailable()) {
                anyAvailable = true;
                if (findRoute(task, vehicle).isPresent()) {
                    return DelayCause.NOT_DISPATCHED;
                }
            }
        }
        return anyAvailable ? DelayCause.NO_ROUTE : DelayCause.NO_VEHICLE;
    }

    /**
     * Dynamiczne przeplanowanie: pojazdy omijają zamknięte drogi, a zadania
     * wstrzymane lub nieosiągalne wracają do kolejki.
     */
    public void replan(String reason) {
        int rerouted = 0;
        int released = 0;
        for (Vehicle vehicle : simulation.getVehicles()) {
            boolean needsRoute = needsNewRoute(vehicle);
            if (vehicle.getStatus() == VehicleStatus.DRIVING) {
                ServiceTask task = vehicle.getTask();
                Optional<Route> route = findRoute(task, vehicle);
                if (route.isEmpty() || simulation.getHaltCause(task) == DelayCause.SAFETY) {
                    task.returnToQueue();
                    vehicle.stop();
                    released++;
                } else if (needsRoute) {
                    vehicle.setRoute(route.get());
                    rerouted++;
                }
            } else if (vehicle.getStatus() == VehicleStatus.RETURNING && needsRoute) {
                vehicle.stop();
                sendHome(vehicle);
            }
        }
        simulation.getRepairService().replan();
        if (simulation.isAutoDispatch()) {
            dispatchAll();
        }
        simulation.getStatistics().countReplan();
        String result = (rerouted > 0 ? ", objazdy: " + rerouted : "")
                + (released > 0 ? ", zawrócone pojazdy: " + released : "");
        simulation.log(EventLevel.INFO, "Przeplanowano kolejkę (" + reason + ")" + result);
    }

    /** Zawraca pojazd sprzed zamkniętego miejsca i sprawdza, czy musi on szukać objazdu. */
    boolean needsNewRoute(Vehicle vehicle) {
        Road closed = simulation.getMap().getClosedRoadAhead(vehicle);
        if (closed != null) {
            vehicle.turnBack(closed.getOtherEnd(vehicle.getAnchor()));
            return true;
        }
        return !simulation.getMap().isPassable(vehicle.getRoute());
    }

    /** Odsyła wolny pojazd do bazy, jeśli istnieje przejazd. */
    void sendHome(Vehicle vehicle) {
        if (vehicle.getStatus() == VehicleStatus.IDLE && !vehicle.isAtHome()) {
            simulation.getMap().findRoute(vehicle.getAnchor(), vehicle.getHome()).ifPresent(vehicle::driveHome);
        }
    }

    /** Zadania przydzielone pojazdom lub trwające. */
    public List<ServiceTask> getActiveTasks() {
        List<ServiceTask> active = new ArrayList<>();
        for (Vehicle vehicle : simulation.getVehicles()) {
            ServiceTask task = vehicle.getTask();
            if (task != null && task.getStatus() != TaskStatus.DONE) {
                active.add(task);
            }
        }
        return active;
    }
}
