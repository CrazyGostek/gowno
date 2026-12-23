package lotnisko.gui;

import lotnisko.auth.User;
import lotnisko.model.*;
import lotnisko.simulation.DelayCause;
import lotnisko.simulation.DispatchException;
import lotnisko.simulation.Simulation;
import lotnisko.simulation.Statistics;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Koordynator Płyty: plany obsługi, wysyłanie pojazdów, przeplanowanie i analiza opóźnień. */
class CoordinatorPanel extends RolePanel {
    @FXML
    private StatTile punctuality;
    @FXML
    private StatTile delay;
    @FXML
    private StatTile queueSize;
    @FXML
    private StatTile vehiclesFree;
    @FXML
    private CheckBox autoPlanning;
    @FXML
    private CheckBox autoDispatch;
    @FXML
    private RepairSection repairs;
    @FXML
    private ListView<Aircraft> aircraftList;
    @FXML
    private Label planTitle;
    @FXML
    private VBox newPlan;
    @FXML
    private VBox taskChoices;
    @FXML
    private Label planTasks;
    @FXML
    private Button priorityButton;
    @FXML
    private ListView<ServiceTask> queueList;
    @FXML
    private ComboBox<Vehicle> vehicleBox;
    @FXML
    private Label routeInfo;
    @FXML
    private Button dispatchButton;
    @FXML
    private BarList bottlenecks;
    @FXML
    private BarList causes;
    @FXML
    private BarList flights;
    @FXML
    private Label counters;

    CoordinatorPanel(Simulation simulation, User user, MapView mapView) {
        super(simulation, user, mapView);
        Ui.load("coordinator_panel.fxml", this);
        autoPlanning.setSelected(simulation.isAutoPlanning());
        autoDispatch.setSelected(simulation.isAutoDispatch());
        repairs.connect(simulation, mapView, true, fault -> true, fault -> { });
        Ui.setCells(aircraftList, this::aircraftTitle, this::aircraftDetail);
        Ui.setCells(queueList, ServiceTask::toString, this::queueDetail);
        aircraftList.getSelectionModel().selectedItemProperty().addListener((o, old, plane) -> {
            mapView.setSelected(plane);
            refreshPlan();
        });
        queueList.getSelectionModel().selectedItemProperty().addListener((o, old, task) -> refreshDispatch());
        vehicleBox.valueProperty().addListener((o, old, vehicle) -> refreshDispatch());

        mapView.setShowAllRoutes(true);
        mapView.setSelection(Set.of(Aircraft.class, Vehicle.class), item -> {
            if (item instanceof Aircraft plane && plane.isAtStand()) {
                aircraftList.getSelectionModel().select(plane);
            }
        });
    }

    @FXML
    private void changeAutoPlanning() {
        simulation.setAutoPlanning(autoPlanning.isSelected());
    }

    @FXML
    private void changeAutoDispatch() {
        simulation.setAutoDispatch(autoDispatch.isSelected());
    }

    @FXML
    private void replan() {
        simulation.getScheduler().replan("decyzja koordynatora");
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

    @FXML
    private void createPlan() {
        Aircraft plane = aircraftList.getSelectionModel().getSelectedItem();
        if (plane == null || plane.getPlan() != null || !plane.isAtStand()) {
            return;
        }
        List<TaskType> types = new ArrayList<>();
        for (Node choice : taskChoices.getChildren()) {
            if (((CheckBox) choice).isSelected()) {
                types.add((TaskType) choice.getUserData());
            }
        }
        simulation.createPlan(plane, types);
        refresh();
    }

    @FXML
    private void raisePriority() {
        Aircraft plane = aircraftList.getSelectionModel().getSelectedItem();
        if (plane != null) {
            simulation.raisePriority(plane);
            refresh();
        }
    }

    @FXML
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

    private static void show(Node node, boolean visible) {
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
