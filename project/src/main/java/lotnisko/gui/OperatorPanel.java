package lotnisko.gui;

import lotnisko.auth.User;
import lotnisko.model.*;
import lotnisko.simulation.DelayCause;
import lotnisko.simulation.EnvironmentSimulator;
import lotnisko.simulation.Simulation;
import lotnisko.simulation.Statistics;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Operator / Technik: wykonywanie zadań własnym pojazdem i zgłaszanie usterek. */
class OperatorPanel extends RolePanel {
    @FXML
    private StatTile done;
    @FXML
    private StatTile working;
    @FXML
    private StatTile waiting;
    @FXML
    private StatTile broken;
    @FXML
    private ComboBox<Vehicle> vehicleBox;
    @FXML
    private Button takeButton;
    @FXML
    private Label taskInfo;
    @FXML
    private ProgressBar progress;
    @FXML
    private Label taskHint;
    @FXML
    private Button startButton;
    @FXML
    private ComboBox<String> faultBox;
    @FXML
    private Button faultButton;
    @FXML
    private RepairSection repairs;
    @FXML
    private ListView<ServiceTask> upcoming;
    @FXML
    private BarList durations;
    @FXML
    private BarList fleet;
    @FXML
    private BarList faults;

    private Vehicle own;
    private int completedBefore;

    OperatorPanel(Simulation simulation, User user, MapView mapView) {
        super(simulation, user, mapView);
        Ui.load("operator_panel.fxml", this);
        vehicleBox.getItems().setAll(simulation.getVehicles());
        vehicleBox.valueProperty().addListener((o, old, vehicle) -> {
            mapView.setSelected(vehicle);
            refresh();
        });
        faultBox.getItems().setAll(EnvironmentSimulator.getFaultTypes());
        faultBox.getSelectionModel().selectFirst();
        repairs.connect(simulation, mapView, false, fault -> fault instanceof Vehicle, fault -> { });
        Ui.setCells(upcoming, ServiceTask::toString,
                task -> "Czeka " + Ui.minutes(task.getWaitingTime()) + " - "
                        + simulation.getScheduler().getWaitingCause(task));

        mapView.setSelection(Set.of(Vehicle.class), item -> {
            if (own == null && vehicleBox.getItems().contains(item)) {
                vehicleBox.setValue((Vehicle) item);
            }
        });

        refresh();
    }

    @FXML
    private void takeOrGiveBack() {
        if (own != null) {
            giveBack();
        } else {
            Vehicle vehicle = vehicleBox.getValue();
            if (vehicle == null || vehicle.getOperator() != null) {
                return;
            }
            simulation.takeOver(vehicle, user.displayName());
            own = vehicle;
            completedBefore = vehicle.getCompletedTasks();
            mapView.setOwnVehicle(vehicle);
        }
        refresh();
    }

    private void giveBack() {
        simulation.giveBack(own);
        own = null;
        mapView.setOwnVehicle(null);
    }

    @FXML
    private void startTask() {
        if (own != null && own.getStatus() == VehicleStatus.WAITING_FOR_OPERATOR) {
            simulation.startTask(own);
            refresh();
        }
    }

    @FXML
    private void reportFault() {
        if (own != null) {
            simulation.reportFault(own, faultBox.getValue());
            refresh();
        }
    }

    @Override
    void refresh() {
        Vehicle vehicle = own != null ? own : vehicleBox.getValue();
        boolean taken = own == null && vehicle != null && vehicle.getOperator() != null;
        vehicleBox.setDisable(own != null);
        takeButton.setText(own != null ? "Oddaj pojazd" : taken ? "Zajęty: " + vehicle.getOperator() : "Przejmij pojazd");
        takeButton.setDisable(vehicle == null || taken);
        faultButton.setDisable(own == null || own.isBroken());
        startButton.setDisable(own == null || own.getStatus() != VehicleStatus.WAITING_FOR_OPERATOR);
        refreshTask(vehicle);

        repairs.refresh();

        List<ServiceTask> queue = new ArrayList<>();
        for (ServiceTask task : simulation.getScheduler().getQueue()) {
            if (vehicle != null && vehicle.canPerform(task.getType())) {
                queue.add(task);
            }
        }
        Ui.sync(upcoming, queue);

        done.set(own == null ? "-" : String.valueOf(own.getCompletedTasks() - completedBefore),
                own == null ? "przejmij pojazd" : "od przejęcia " + own.getCode());
        working.set(vehicle == null ? "-" : Ui.minutes(vehicle.getWorkingTime()),
                vehicle == null ? "wybierz pojazd" : vehicle.toString());
        waiting.set(vehicle == null ? "-" : String.valueOf(queue.size()), "zadania w kolejce");
        broken.set(String.valueOf(simulation.getVehicles().stream().filter(Vehicle::isBroken).count()), "usterki łącznie: " + simulation.getStatistics().getFaults());
        refreshStatistics();
    }

    private void refreshTask(Vehicle vehicle) {
        ServiceTask task = vehicle == null ? null : vehicle.getTask();
        progress.setProgress(task == null ? 0 : task.getProgress());
        if (vehicle == null) {
            taskInfo.setText("Nie wybrano pojazdu.");
            taskHint.setText("Po przejęciu pojazdu to Ty rozpoczynasz jego zadania.");
        } else if (task == null) {
            taskInfo.setText(vehicle.getStatus() + (vehicle.isBroken() ? ": " + vehicle.getFault() : ""));
            taskHint.setText(vehicle.isBroken() ? "Zadanie wróciło do kolejki. Ekipę techniczną wysyła koordynator."
                    : "Zadanie przydzieli koordynator lub automat.");
        } else {
            DelayCause halt = simulation.getHaltCause(task);
            taskInfo.setText(task + "\n" + task.getAircraft().getStand().getName() + ", " + vehicle.getStatus());
            if (halt != null) {
                taskHint.setText("✕ Praca wstrzymana: " + halt);
            } else if (vehicle.getStatus() == VehicleStatus.WAITING_FOR_OPERATOR) {
                taskHint.setText("▲ Pojazd jest na miejscu. Rozpocznij zadanie.");
            } else if (vehicle.getStatus() == VehicleStatus.WORKING) {
                taskHint.setText("Pozostało " + Ui.minutes(task.getRemaining()) + " z " + Ui.minutes(task.getType().getDuration()));
            } else {
                taskHint.setText("Trasa jest zaznaczona na mapie.");
            }
        }
    }

    private void refreshStatistics() {
        Statistics stats = simulation.getStatistics();
        List<BarList.Bar> times = new ArrayList<>();
        for (TaskType type : TaskType.values()) {
            double value = stats.getAverageDuration(type);
            if (value > 0) {
                times.add(new BarList.Bar(type.toString(), value,
                        String.format("%.1f (%.0f) min", value, type.getDuration())));
            }
        }
        durations.setBars(times);
        List<BarList.Bar> tasks = new ArrayList<>();
        List<BarList.Bar> problems = new ArrayList<>();
        for (Vehicle vehicle : simulation.getVehicles()) {
            if (vehicle.getCompletedTasks() > 0) {
                tasks.add(new BarList.Bar(vehicle.toString(), vehicle.getCompletedTasks(),
                        String.valueOf(vehicle.getCompletedTasks())));
            }
            if (vehicle.getFaultCount() > 0) {
                problems.add(new BarList.Bar(vehicle.toString(), vehicle.getFaultCount(),
                        String.valueOf(vehicle.getFaultCount())));
            }
        }
        fleet.setBars(tasks);
        faults.setBars(problems);
    }

    @Override
    void onLogout() {
        if (own != null) {
            giveBack();
        }
    }
}
