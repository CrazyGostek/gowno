package lotnisko.gui;

import lotnisko.auth.User;
import lotnisko.model.*;
import lotnisko.simulation.DelayCause;
import lotnisko.simulation.EnvironmentSimulator;
import lotnisko.simulation.Simulation;
import lotnisko.simulation.Statistics;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Operator / Technik: wykonywanie zadań własnym pojazdem i zgłaszanie usterek. */
class OperatorPanel extends RolePanel {
    private final StatTile done = new StatTile("Moje zadania");
    private final StatTile working = new StatTile("Czas pracy pojazdu");
    private final StatTile waiting = new StatTile("Czeka na mój typ pojazdu");
    private final StatTile broken = new StatTile("Pojazdy z usterką");

    private final ComboBox<Vehicle> vehicleBox = new ComboBox<>();
    private final Button takeButton = Ui.primary("Przejmij pojazd", this::takeOrGiveBack);
    private final Label taskInfo = new Label("");
    private final Label taskHint = Ui.secondary("");
    private final ProgressBar progress = new ProgressBar(0);
    private final Button startButton = Ui.primary("Rozpocznij zadanie", this::startTask);

    private final ComboBox<String> faultBox = new ComboBox<>();
    private final Button faultButton = Ui.button("Zgłoś usterkę", this::reportFault);
    private final ListView<Vehicle> brokenList;
    private final Button repairButton = Ui.button("Rozpocznij naprawę", this::repair);
    private final ListView<ServiceTask> upcoming;

    private final BarList durations = new BarList("Dane pojawią się po pierwszych zadaniach.");
    private final BarList fleet = new BarList("Dane pojawią się po pierwszych zadaniach.");
    private final BarList faults = new BarList("Nie było jeszcze usterek.");

    private Vehicle own;
    private int completedBefore;

    OperatorPanel(Simulation simulation, User user, MapView mapView) {
        super(simulation, user, mapView);
        vehicleBox.getItems().setAll(simulation.getVehicles());
        vehicleBox.setPromptText("Wybierz pojazd z listy lub na mapie");
        vehicleBox.setMaxWidth(Double.MAX_VALUE);
        vehicleBox.valueProperty().addListener((o, old, vehicle) -> {
            mapView.setSelected(vehicle);
            refresh();
        });
        faultBox.getItems().setAll(EnvironmentSimulator.getFaultTypes());
        faultBox.getSelectionModel().selectFirst();
        faultBox.setMaxWidth(Double.MAX_VALUE);
        progress.setMaxWidth(Double.MAX_VALUE);
        taskInfo.setWrapText(true);
        faultButton.getStyleClass().add("danger");
        brokenList = Ui.list(100, "Wszystkie pojazdy są sprawne.", Vehicle::toString, this::brokenDetail);
        upcoming = Ui.list(120, "Żadne zadanie nie czeka.", ServiceTask::toString,
                task -> "Czeka " + Ui.minutes(task.getWaitingTime()) + " - "
                        + simulation.getScheduler().getWaitingCause(task));

        mapView.setSelection(Set.of(Vehicle.class), item -> {
            if (own == null) {
                vehicleBox.setValue((Vehicle) item);
            }
        });

        VBox actions = new VBox(
                section("Mój pojazd", vehicleBox, takeButton),
                section("Bieżące zadanie", taskInfo, progress, taskHint, startButton),
                section("Usterka mojego pojazdu", faultBox, faultButton),
                section("Naprawy", brokenList, repairButton),
                section("Kolejne zadania dla tego typu pojazdu", upcoming));
        VBox statistics = new VBox(
                section("Średni czas zadania", Ui.secondary("W nawiasie norma czasowa"), durations),
                section("Wykonane zadania według pojazdu", fleet),
                section("Usterki według pojazdu", faults));
        build(new StatTile[]{done, working, waiting, broken}, actions, statistics);
        refresh();
    }

    private String brokenDetail(Vehicle vehicle) {
        return vehicle.getFault() + ", gotowy za " + Ui.minutes(vehicle.getRepairTime())
                + (vehicle.isUnderRepair() ? " (naprawia technik)" : "");
    }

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

    private void startTask() {
        if (own != null && own.getStatus() == VehicleStatus.WAITING_FOR_OPERATOR) {
            simulation.startTask(own);
            refresh();
        }
    }

    private void reportFault() {
        if (own != null) {
            simulation.reportFault(own, faultBox.getValue());
            refresh();
        }
    }

    private void repair() {
        Vehicle vehicle = brokenList.getSelectionModel().getSelectedItem();
        if (vehicle != null && vehicle.isBroken()) {
            simulation.sendTechnician(vehicle);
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

        List<Vehicle> brokenVehicles = simulation.getVehicles().stream().filter(Vehicle::isBroken).toList();
        Ui.sync(brokenList, brokenVehicles);
        Vehicle toRepair = brokenList.getSelectionModel().getSelectedItem();
        repairButton.setDisable(toRepair == null || toRepair.isUnderRepair());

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
        broken.set(String.valueOf(brokenVehicles.size()), "usterki łącznie: " + simulation.getStatistics().getFaults());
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
            taskHint.setText(vehicle.isBroken() ? "Zadanie wróciło do kolejki. Naprawę rozpoczniesz niżej."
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
