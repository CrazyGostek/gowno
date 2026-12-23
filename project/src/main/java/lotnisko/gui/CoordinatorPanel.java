package lotnisko.gui;

import lotnisko.auth.User;
import lotnisko.model.*;
import lotnisko.simulation.DelayCause;
import lotnisko.simulation.DispatchException;
import lotnisko.simulation.Simulation;
import lotnisko.simulation.Statistics;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Koordynator Płyty: plany obsługi, wysyłanie pojazdów, przeplanowanie i analiza opóźnień. */
class CoordinatorPanel extends RolePanel {
    private final StatTile punctuality = new StatTile("Punktualność");
    private final StatTile delay = new StatTile("Średnie opóźnienie");
    private final StatTile queueSize = new StatTile("Zadania w kolejce");
    private final StatTile vehiclesFree = new StatTile("Wolne pojazdy");

    private final ListView<Aircraft> aircraftList;
    private final Label planTitle = Ui.secondary("");
    private final VBox newPlan = new VBox(6);
    private final Map<TaskType, CheckBox> taskChoices = new EnumMap<>(TaskType.class);
    private final Label planTasks = new Label();
    private final Button priorityButton = Ui.button("Podnieś priorytet", this::raisePriority);

    private final ListView<ServiceTask> queueList;
    private final ComboBox<Vehicle> vehicleBox = new ComboBox<>();
    private final Label routeInfo = Ui.secondary("");
    private final Button dispatchButton = Ui.primary("Wyślij pojazd", this::dispatch);

    private final RepairSection repairs;

    private final BarList bottlenecks = new BarList("Dane pojawią się po pierwszych zadaniach.");
    private final BarList causes = new BarList("Na razie nic nie czeka.");
    private final BarList flights = new BarList("Dane pojawią się po pierwszym odlocie.");
    private final Label counters = Ui.secondary("");

    CoordinatorPanel(Simulation simulation, User user, MapView mapView) {
        super(simulation, user, mapView);
        repairs = new RepairSection(simulation, mapView, true, fault -> true, fault -> { });
        aircraftList = Ui.list(150, "Brak samolotów na stanowiskach.", this::aircraftTitle, this::aircraftDetail);
        queueList = Ui.list(130, "Kolejka jest pusta.", ServiceTask::toString, this::queueDetail);
        aircraftList.getSelectionModel().selectedItemProperty().addListener((o, old, plane) -> {
            mapView.setSelected(plane);
            refreshPlan();
        });
        queueList.getSelectionModel().selectedItemProperty().addListener((o, old, task) -> refreshDispatch());
        vehicleBox.valueProperty().addListener((o, old, vehicle) -> refreshDispatch());
        vehicleBox.setPromptText("Wybierz pojazd");
        vehicleBox.setMaxWidth(Double.MAX_VALUE);

        for (TaskType type : TaskType.values()) {
            if (type != TaskType.PUSHBACK && type != TaskType.DEICING) {
                CheckBox choice = new CheckBox(type.toString());
                choice.setSelected(true);
                taskChoices.put(type, choice);
                newPlan.getChildren().add(choice);
            }
        }
        newPlan.getChildren().addAll(
                Ui.secondary("Wypychanie jest dodawane zawsze, a odladzanie przy gołoledzi. "
                        + "Kolejność i zależności program wyznaczy sam."),
                Ui.primary("Utwórz plan obsługi", this::createPlan));

        mapView.setShowAllRoutes(true);
        mapView.setSelection(Set.of(Aircraft.class, Vehicle.class), item -> {
            if (item instanceof Aircraft plane && plane.isAtStand()) {
                aircraftList.getSelectionModel().select(plane);
            }
        });

        VBox automation = section("Tryb pracy",
                Ui.checkBox("Twórz plany automatycznie", simulation.isAutoPlanning(), simulation::setAutoPlanning),
                Ui.checkBox("Wysyłaj pojazdy automatycznie", simulation.isAutoDispatch(), simulation::setAutoDispatch));
        VBox actions = new VBox(automation,
                section("Usterki do naprawy", repairs),
                section("Samoloty na stanowiskach", aircraftList, planTitle, newPlan, planTasks, priorityButton),
                section("Kolejka zadań", queueList, vehicleBox, routeInfo,
                        new HBox(8, dispatchButton, Ui.button("Przeplanuj kolejkę",
                                () -> simulation.getScheduler().replan("decyzja koordynatora")))));
        VBox statistics = new VBox(
                section("Wąskie gardła", Ui.secondary("Średni czas od gotowości zadania do jego rozpoczęcia"),
                        bottlenecks),
                section("Przyczyny oczekiwania", Ui.secondary("Suma minut oczekiwania wszystkich zadań"), causes),
                section("Opóźnienia ostatnich odlotów", flights),
                section("Podsumowanie zmiany", counters));
        build(new StatTile[]{punctuality, delay, queueSize, vehiclesFree}, actions, statistics);
    }

    private String aircraftTitle(Aircraft plane) {
        return plane + "  " + plane.getModel() + (plane.getPriority() > 0 ? "  ▲ priorytet " + plane.getPriority() : "");
    }

    private String aircraftDetail(Aircraft plane) {
        double late = plane.getExpectedDelay(simulation.getTime());
        String text = "Odlot " + Simulation.formatTime(plane.getScheduledDeparture());
        if (late >= 1) {
            text += ", opóźnienie " + Ui.minutes(late);
        }
        if (plane.isRestricted()) {
            return text + ", obsługa wstrzymana";
        }
        return text + (plane.getPlan() == null ? ", brak planu" : ", wykonano " + Ui.percent(plane.getPlan().getProgress()));
    }

    private String queueDetail(ServiceTask task) {
        return "Czeka " + Ui.minutes(task.getWaitingTime()) + " - " + simulation.getScheduler().getWaitingCause(task);
    }

    private void createPlan() {
        Aircraft plane = aircraftList.getSelectionModel().getSelectedItem();
        if (plane == null || plane.getPlan() != null || !plane.isAtStand()) {
            return;
        }
        List<TaskType> types = new ArrayList<>();
        taskChoices.forEach((type, box) -> {
            if (box.isSelected()) {
                types.add(type);
            }
        });
        simulation.createPlan(plane, types);
        refresh();
    }

    private void raisePriority() {
        Aircraft plane = aircraftList.getSelectionModel().getSelectedItem();
        if (plane != null) {
            simulation.raisePriority(plane);
            refresh();
        }
    }

    private void dispatch() {
        ServiceTask task = queueList.getSelectionModel().getSelectedItem();
        Vehicle vehicle = vehicleBox.getValue();
        if (task == null || vehicle == null) {
            return;
        }
        try {
            simulation.getScheduler().dispatch(task, vehicle);
            mapView.setSelected(vehicle);
            refresh();
        } catch (DispatchException e) {
            routeInfo.setText("✕ " + e.getMessage());
        }
    }

    private void refreshPlan() {
        Aircraft plane = aircraftList.getSelectionModel().getSelectedItem();
        boolean hasPlan = plane != null && plane.getPlan() != null;
        planTitle.setText(plane == null ? "Wybierz samolot z listy lub na mapie." : "Plan obsługi: " + plane);
        show(newPlan, plane != null && !hasPlan);
        show(planTasks, hasPlan);
        show(priorityButton, hasPlan);
        if (hasPlan) {
            StringBuilder text = new StringBuilder();
            for (ServiceTask task : plane.getPlan().getTasks()) {
                String mark = task.isDone() ? "✓" : task.getStatus() == TaskStatus.WAITING ? "○" : "●";
                text.append(text.isEmpty() ? "" : "\n").append(mark).append("  ").append(task.getType());
                if (task.getStatus() == TaskStatus.IN_PROGRESS) {
                    text.append(" - ").append(Ui.percent(task.getProgress()));
                } else if (task.getStatus() == TaskStatus.ASSIGNED) {
                    text.append(" - jedzie ").append(task.getVehicle().getCode());
                } else if (task.isReady()) {
                    text.append(" - w kolejce");
                }
            }
            planTasks.setText(text.toString());
        }
    }

    private static void show(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    /** Sprawdzenie przejezdności dróg, zanim koordynator wyśle pojazd. */
    private void refreshDispatch() {
        ServiceTask task = queueList.getSelectionModel().getSelectedItem();
        List<Vehicle> matching = new ArrayList<>();
        if (task != null) {
            for (Vehicle vehicle : simulation.getVehicles()) {
                if (vehicle.canPerform(task.getType())) {
                    matching.add(vehicle);
                }
            }
        }
        Ui.sync(vehicleBox, matching);
        Vehicle vehicle = vehicleBox.getValue();
        mapView.setPreviewRoute(List.of());
        dispatchButton.setDisable(true);
        if (task == null) {
            routeInfo.setText("Wybierz zadanie z kolejki, aby ręcznie wysłać pojazd.");
        } else if (vehicle == null) {
            routeInfo.setText("Wybierz pojazd, aby sprawdzić przejezdność dróg.");
        } else {
            try {
                Route route = simulation.getScheduler().checkDispatch(task, vehicle);
                double time = route.length() / vehicle.getSpeed(simulation.getEnvironment().getWeather());
                routeInfo.setText("✓ Trasa przejezdna, dojazd około " + Ui.minutes(Math.max(1, time)) + ".");
                mapView.setPreviewRoute(route.nodes());
                dispatchButton.setDisable(false);
            } catch (DispatchException e) {
                routeInfo.setText("✕ " + e.getMessage());
            }
        }
    }

    @Override
    void refresh() {
        Statistics stats = simulation.getStatistics();
        List<ServiceTask> queue = simulation.getScheduler().getQueue();
        long free = simulation.getVehicles().stream().filter(Vehicle::isAvailable).count();
        long broken = simulation.getVehicles().stream().filter(Vehicle::isBroken).count();
        punctuality.set(stats.getFlights().isEmpty() ? "-" : Ui.percent(stats.getPunctuality() / 100),
                "odloty: " + stats.getFlights().size());
        delay.set(Ui.minutes(stats.getAverageDelay()), "na odlot");
        queueSize.set(String.valueOf(queue.size()), "w realizacji: " + simulation.getScheduler().getActiveTasks().size());
        vehiclesFree.set(free + " z " + simulation.getVehicles().size(), "z usterką: " + broken);

        Ui.sync(aircraftList, simulation.getAircraft().stream().filter(Aircraft::isAtStand)
                .sorted(Comparator.comparing(Aircraft::getScheduledDeparture)).toList());
        Ui.sync(queueList, queue);
        repairs.refresh();
        refreshPlan();
        refreshDispatch();
        refreshStatistics(stats);
    }

    private void refreshStatistics(Statistics stats) {
        List<BarList.Bar> waiting = new ArrayList<>();
        for (TaskType type : TaskType.values()) {
            double value = stats.getAverageWaiting(type);
            if (value > 0) {
                waiting.add(new BarList.Bar(type.toString(), value, String.format("%.1f min", value)));
            }
        }
        waiting.sort(Comparator.comparing(BarList.Bar::value).reversed());
        bottlenecks.setBars(waiting);

        List<BarList.Bar> lost = new ArrayList<>();
        for (DelayCause cause : DelayCause.values()) {
            double value = stats.getLostTime(cause);
            if (value >= 1) {
                lost.add(new BarList.Bar(cause.toString(), value, Ui.minutes(value)));
            }
        }
        lost.sort(Comparator.comparing(BarList.Bar::value).reversed());
        causes.setBars(lost);

        List<Statistics.FlightRecord> all = stats.getFlights();
        List<BarList.Bar> last = new ArrayList<>();
        for (Statistics.FlightRecord flight : all.subList(Math.max(0, all.size() - 8), all.size())) {
            last.add(new BarList.Bar(flight.flight(), flight.delay(),
                    flight.delay() < 1 ? "na czas" : Ui.minutes(flight.delay())));
        }
        Collections.reverse(last);
        flights.setBars(last);
        counters.setText("Przyloty: " + stats.getArrivals() + "\nWysłane pojazdy: " + stats.getDispatches()
                + "\nPrzeplanowania: " + stats.getReplans() + "\nUsterki sprzętu: " + stats.getFaults());
    }
}
