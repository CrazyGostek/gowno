package lotnisko.gui;

import lotnisko.auth.User;
import lotnisko.model.AircraftStatus;
import lotnisko.model.Weather;
import lotnisko.simulation.EnvironmentSimulator;
import lotnisko.simulation.EventLevel;
import lotnisko.simulation.Simulation;
import lotnisko.simulation.SimulationEvent;
import lotnisko.simulation.SimulationListener;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;

/** Główne okno zalogowanej osoby: płyta po lewej, panel jej roli po prawej. */
class DashboardWindow implements SimulationListener {
    private final AirportApp app;
    private final Simulation simulation;
    private final User user;
    private final Stage stage = new Stage();
    private final MapView mapView;
    private final RolePanel panel;

    private final Label clock = new Label();
    private final Label weather = new Label();
    private final Label traffic = new Label();
    private final Label alarm = new Label();
    private final ListView<SimulationEvent> log = new ListView<>();

    DashboardWindow(AirportApp app, Simulation simulation, User user) {
        this.app = app;
        this.simulation = simulation;
        this.user = user;
        mapView = new MapView(simulation);
        panel = createPanel();

        VBox.setVgrow(mapView, Priority.ALWAYS);
        VBox left = new VBox(8, mapView, Ui.header("Dziennik zdarzeń"), log);
        left.getStyleClass().add("map-side");
        createLog();
        alarm.getStyleClass().add("alarm");
        alarm.setMaxWidth(Double.MAX_VALUE);

        BorderPane root = new BorderPane(left);
        root.setTop(new VBox(createTopBar(), alarm));
        root.setRight(panel);

        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(root, Math.min(1420, screen.getWidth() - 20), Math.min(860, screen.getHeight() - 50));
        Ui.applyStyle(scene);
        stage.setTitle("Lotnisko - " + user.role());
        stage.setMinWidth(1000);
        stage.setMinHeight(600);
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> {
            e.consume();
            logout();
        });
        simulation.addListener(this);
        log.getItems().setAll(simulation.getEvents());
    }

    /** Tu login zamienia się na wersję programu: każda rola ma własny panel. */
    private RolePanel createPanel() {
        return switch (user.role()) {
            case COORDINATOR -> new CoordinatorPanel(simulation, user, mapView);
            case OPERATOR -> new OperatorPanel(simulation, user, mapView);
            case SAFETY -> new SafetyPanel(simulation, user, mapView);
            case ENVIRONMENT -> new EnvironmentPanel(simulation, user, mapView);
        };
    }

    private HBox createTopBar() {
        Label role = new Label(user.role().toString());
        role.getStyleClass().add("role");
        clock.getStyleClass().add("clock");
        HBox bar = new HBox(18, role, clock, weather, traffic, Ui.spacer(), Ui.secondary(user.displayName()),
                Ui.button("Zaloguj kolejną osobę", app::showLogin), Ui.button("Wyloguj", this::logout));
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("top-bar");
        return bar;
    }

    private void createLog() {
        log.setPrefHeight(130);
        log.setMinHeight(130);
        log.getStyleClass().add("log");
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
        EnvironmentSimulator environment = simulation.getEnvironment();
        clock.setText(Simulation.formatTime(simulation.getTime()) + (simulation.isPaused() ? "  pauza" : ""));
        String forecast = environment.isAutoWeather()
                ? "  (za " + Ui.minutes(environment.getWeatherLeft()) + ": " + environment.getNextWeather() + ")" : "";
        weather.setText("Pogoda: " + environment.getWeather() + forecast);
        long parked = simulation.countAircraft(AircraftStatus.AT_STAND);
        traffic.setText("Na stanowiskach: " + parked + "/" + simulation.getMap().getStands().size()
                + "   W powietrzu: " + simulation.countAircraft(AircraftStatus.WAITING_TO_LAND));
        refreshAlarm(environment.getWeather());
        panel.refresh();
    }

    private void refreshAlarm(Weather current) {
        String text = "";
        if (simulation.getMap().getApron().isRestricted()) {
            text = "✕ Cała płyta wstrzymana: " + simulation.getMap().getApron().getReason();
        } else if (current == Weather.STORM) {
            text = "✕ Alarm pogodowy: burza. Prace przy samolotach są wstrzymane do ustania wyładowań.";
        } else if (current == Weather.ICE) {
            text = "▲ Alarm pogodowy: gołoledź. Pojazdy jeżdżą wolniej, do planów dodano odladzanie.";
        }
        long waiting = simulation.getRepairService().countUnattended();
        if (waiting > 0) {
            text += (text.isEmpty() ? "" : "\n") + "▲ Usterki bez wysłanej ekipy: " + waiting;
        }
        alarm.setText(text);
        alarm.setVisible(!text.isEmpty());
        alarm.setManaged(!text.isEmpty());
    }

    void show() {
        refresh();
        stage.show();
    }

    private void logout() {
        app.closeDashboard(this);
    }

    void close() {
        simulation.removeListener(this);
        panel.onLogout();
        stage.close();
    }

    User getUser() {
        return user;
    }

    Stage getStage() {
        return stage;
    }

    RolePanel getPanel() {
        return panel;
    }
}
