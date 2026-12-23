package lotnisko.gui;

import lotnisko.model.AircraftStatus;
import lotnisko.simulation.EventLevel;
import lotnisko.simulation.Simulation;
import lotnisko.simulation.SimulationEvent;
import lotnisko.simulation.SimulationListener;
import javafx.fxml.FXML;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;

/** Główne okno: płyta lotniska i dziennik zdarzeń. */
class DashboardWindow implements SimulationListener {
    private final Simulation simulation;
    private final Stage stage;
    private final MapView mapView;

    @FXML
    private BorderPane root;
    @FXML
    private VBox mapSide;
    @FXML
    private Label clock;
    @FXML
    private Label traffic;
    @FXML
    private ListView<SimulationEvent> log;

    DashboardWindow(Simulation simulation, Stage stage) {
        this.simulation = simulation;
        this.stage = stage;
        mapView = new MapView(simulation);

        Ui.load("main_window.fxml", this);
        VBox.setVgrow(mapView, Priority.ALWAYS);
        mapSide.getChildren().add(0, mapView);
        createLog();

        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(root, Math.min(1420, screen.getWidth() - 20), Math.min(860, screen.getHeight() - 50));
        Ui.applyStyle(scene);
        stage.setTitle("Lotnisko");
        stage.setMinWidth(1000);
        stage.setMinHeight(600);
        stage.setScene(scene);
        simulation.addListener(this);
        log.getItems().setAll(simulation.getEvents());
    }

    private void createLog() {
        log.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(SimulationEvent event, boolean empty) {
                super.updateItem(event, empty);
                getStyleClass().removeAll("log-warning", "log-alarm");
                if (empty || event == null) {
                    setText(null);
                    return;
                }
                String mark = switch (event.level()) {
                    case INFO -> "   ";
                    case WARNING -> "▲ ";
                    case ALARM -> "✕ ";
                };
                setText(Simulation.formatTime(event.time()) + "  " + mark + event.message());
                if (event.level() != EventLevel.INFO) {
                    getStyleClass().add(event.level() == EventLevel.ALARM ? "log-alarm" : "log-warning");
                }
            }
        });
    }

    @Override
    public void onEvent(SimulationEvent event) {
        log.getItems().add(0, event);
        if (log.getItems().size() > 200) {
            log.getItems().remove(200, log.getItems().size());
        }
    }

    void drawMap(double seconds) {
        mapView.draw(seconds);
    }

    void refresh() {
        clock.setText(Simulation.formatTime(simulation.getTime()));
        long parked = simulation.countAircraft(AircraftStatus.AT_STAND);
        traffic.setText("Na stanowiskach: " + parked + "/" + simulation.getMap().getStands().size()
                + "   W powietrzu: " + simulation.countAircraft(AircraftStatus.WAITING_TO_LAND));
    }

    void show() {
        refresh();
        stage.show();
    }
}
