package lotnisko.simulation;

import lotnisko.model.AirportMap;
import lotnisko.model.Incident;
import lotnisko.model.Node;
import lotnisko.model.Point;
import lotnisko.model.Repairable;
import lotnisko.model.Road;
import lotnisko.model.Route;
import lotnisko.model.ServiceCar;
import lotnisko.model.Vehicle;
import lotnisko.model.VehicleStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/** Ekipy techniczne. Same nie wyjeżdżają: do każdej usterki ktoś musi je wysłać. */
public class RepairService {
    /** Tak daleko od zagrożenia zatrzymuje się ekipa. */
    private static final double SAFE_DISTANCE = 22;

    /** Dojazd: trasa drogami i miejsce postoju przy usterce. */
    private record Access(Route route, Point place) {
    }

    private final Simulation simulation;
    private final AirportMap map;
    private final List<ServiceCar> crews = new ArrayList<>();

    RepairService(Simulation simulation) {
        this.simulation = simulation;
        map = simulation.getMap();
        crews.add(new ServiceCar(1, map.getDepot(), new Point(120, 626)));
        crews.add(new ServiceCar(2, map.getDepot(), new Point(210, 590)));
    }

    public List<ServiceCar> getCrews() {
        return Collections.unmodifiableList(crews);
    }

    /** Usterki, których nikt jeszcze nie usunął. */
    public List<Repairable> getFaults() {
        List<Repairable> faults = new ArrayList<>(simulation.getIncidents());
        faults.addAll(simulation.getVehicles());
        faults.removeIf(fault -> !fault.needsRepair());
        return faults;
    }

    /** Ekipa, która jedzie do usterki albo ją usuwa; null, gdy nikogo nie wysłano. */
    public ServiceCar getCrew(Repairable fault) {
        for (ServiceCar crew : crews) {
            if (crew.getJob() == fault) {
                return crew;
            }
        }
        return null;
    }

    public long countUnattended() {
        return getFaults().stream().filter(fault -> getCrew(fault) == null).count();
    }

    /** Wysyła najbliższą wolną ekipę. */
    public ServiceCar send(Repairable fault) throws DispatchException {
        if (!fault.needsRepair()) {
            throw new DispatchException(DelayCause.NO_VEHICLE, "Ta usterka jest już usunięta.");
        }
        if (getCrew(fault) != null) {
            throw new DispatchException(DelayCause.NO_VEHICLE, "Ekipa " + getCrew(fault).getCode() + " już się tym zajmuje.");
        }
        if (crews.stream().noneMatch(ServiceCar::isAvailable)) {
            throw new DispatchException(DelayCause.NO_VEHICLE, "Wszystkie ekipy są zajęte.");
        }
        ServiceCar best = null;
        Access bestAccess = null;
        for (ServiceCar crew : crews) {
            Optional<Access> access = crew.isAvailable() ? findAccess(crew, fault) : Optional.empty();
            if (access.isPresent()
                    && (best == null || access.get().route().length() < bestAccess.route().length())) {
                best = crew;
                bestAccess = access.get();
            }
        }
        if (best == null) {
            throw new DispatchException(DelayCause.NO_ROUTE,
                    "Ekipa nie ma przejazdu. Najpierw otwórz lub napraw drogę bliżej bazy.");
        }
        best.driveToJob(fault, bestAccess.route(), bestAccess.place());
        simulation.log(EventLevel.INFO, "Wysłano ekipę " + best.getCode() + ": " + fault.getFaultName());
        return best;
    }

    private Optional<Access> findAccess(ServiceCar crew, Repairable fault) {
        if (fault instanceof Vehicle vehicle) {
            return map.findRoute(crew.getAnchor(), vehicle.getAnchor())
                    .map(route -> new Access(route, vehicle.getPosition().plus(16, 14)));
        }
        // do zagrożenia można podjechać z obu stron drogi, ale nie przez jej środek
        Road road = ((Incident) fault).getRoad();
        Access best = null;
        for (Node end : List.of(road.getFrom(), road.getTo())) {
            Optional<Route> route = map.findRoute(crew.getAnchor(), end);
            if (route.isPresent() && (best == null || route.get().length() < best.route().length())) {
                double distance = Math.max(0, road.getLength() / 2 - SAFE_DISTANCE);
                best = new Access(route.get(),
                        end.getPosition().towards(road.getOtherEnd(end).getPosition(), distance));
            }
        }
        return Optional.ofNullable(best);
    }

    void update(double minutes) {
        for (ServiceCar crew : crews) {
            double distance = crew.getSpeed(simulation.getEnvironment().getWeather()) * minutes;
            switch (crew.getStatus()) {
                case IDLE -> simulation.getScheduler().sendHome(crew);
                case DRIVING -> {
                    if (crew.move(distance)) {
                        crew.startWork();
                    }
                }
                case WORKING -> repair(crew, minutes);
                case RETURNING -> {
                    if (crew.move(distance)) {
                        crew.park();
                    }
                }
                case BROKEN, WAITING_FOR_OPERATOR -> {
                    // ekipy się nie psują i nie mają operatorów
                }
            }
        }
    }

    private void repair(ServiceCar crew, double minutes) {
        Repairable fault = crew.getJob();
        String name = fault.getFaultName();
        fault.repair(minutes);
        if (!fault.needsRepair()) {
            crew.stop();
            simulation.log(EventLevel.INFO, "Ekipa " + crew.getCode() + " usunęła: " + name);
        }
    }

    /** Po zamknięciu drogi ekipy szukają objazdu tak samo jak inne pojazdy. */
    void replan() {
        for (ServiceCar crew : crews) {
            if (!simulation.getScheduler().needsNewRoute(crew)) {
                continue;
            }
            if (crew.getStatus() == VehicleStatus.RETURNING) {
                crew.stop();
            } else if (crew.getStatus() == VehicleStatus.DRIVING) {
                Repairable fault = crew.getJob();
                Optional<Access> access = findAccess(crew, fault);
                if (access.isPresent()) {
                    crew.driveToJob(fault, access.get().route(), access.get().place());
                } else {
                    crew.stop();
                    simulation.log(EventLevel.WARNING, "Ekipa " + crew.getCode()
                            + " nie ma przejazdu, wyślij ją ponownie: " + fault.getFaultName());
                }
            }
        }
    }
}
