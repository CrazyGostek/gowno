package lotnisko.gui;

import lotnisko.auth.User;
import lotnisko.model.*;
import lotnisko.simulation.DelayCause;
import lotnisko.simulation.EnvironmentSimulator;
import lotnisko.simulation.Simulation;
import lotnisko.simulation.Statistics;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Symulator Pogody i Ruchu: steruje warunkami, przylotami, incydentami i tempem symulacji. */
class EnvironmentPanel extends RolePanel {
    private final EnvironmentSimulator environment;

    @FXML
    private StatTile weather;
    @FXML
    private StatTile weatherLoss;
    @FXML
    private StatTile arrivals;
    @FXML
    private StatTile occupancy;
    @FXML
    private ToggleGroup weatherGroup;
    @FXML
    private Label forecast;
    @FXML
    private CheckBox autoWeather;
    @FXML
    private Label trafficInfo;
    @FXML
    private Slider interval;
    @FXML
    private CheckBox autoTraffic;
    @FXML
    private CheckBox randomIncidents;
    @FXML
    private ComboBox<Road> roadBox;
    @FXML
    private ComboBox<String> hazardBox;
    @FXML
    private ToggleGroup speedGroup;
    @FXML
    private ToggleButton pause;
    @FXML
    private BarList weatherTime;
    @FXML
    private BarList trafficState;
    @FXML
    private Label impact;

    EnvironmentPanel(Simulation simulation, User user, MapView mapView) {
        super(simulation, user, mapView);
        environment = simulation.getEnvironment();

        Ui.load("environment_panel.fxml", this);

        autoWeather.setSelected(environment.isAutoWeather());
        autoTraffic.setSelected(environment.isAutoTraffic());
        randomIncidents.setSelected(environment.isRandomIncidents());
        select(speedGroup, simulation.getSpeed());
        interval.setValue(environment.getArrivalInterval());
        interval.valueProperty().addListener((o, old, value) -> {
            environment.setArrivalInterval(value.doubleValue());
            refresh();
        });
        roadBox.getItems().setAll(simulation.getMap().getRoads());
        roadBox.valueProperty().addListener((o, old, road) -> mapView.setSelected(road));
        hazardBox.getItems().setAll(EnvironmentSimulator.getHazardTypes());
        hazardBox.getSelectionModel().selectFirst();
        mapView.setSelection(Set.of(Road.class), item -> roadBox.setValue((Road) item));
        refresh();
    }

    /** Zaznacza przycisk, który ma w pliku FXML przypisaną podaną wartość (userData). */
    private static void select(ToggleGroup group, Object value) {
        for (Toggle toggle : group.getToggles()) {
            if (value.equals(toggle.getUserData())) {
                toggle.setSelected(true);
            }
        }
    }

    @FXML
    private void changeWeather(ActionEvent event) {
        environment.setWeather((Weather) ((Toggle) event.getSource()).getUserData());
        refresh();
    }

    @FXML
    private void changeSpeed(ActionEvent event) {
        Toggle button = (Toggle) event.getSource();
        button.setSelected(true);
        simulation.setSpeed((Double) button.getUserData());
    }

    @FXML
    private void changePause() {
        simulation.setPaused(pause.isSelected());
    }

    @FXML
    private void changeAutoWeather() {
        environment.setAutoWeather(autoWeather.isSelected());
    }

    @FXML
    private void changeAutoTraffic() {
        environment.setAutoTraffic(autoTraffic.isSelected());
    }

    @FXML
    private void changeRandomIncidents() {
        environment.setRandomIncidents(randomIncidents.isSelected());
    }

    @FXML
    private void addArrival() {
        environment.addArrival();
        refresh();
    }

    @FXML
    private void createHazard() {
        if (roadBox.getValue() != null) {
            simulation.reportIncident(roadBox.getValue(), hazardBox.getValue());
        }
    }

    @Override
    void refresh() {
        Statistics stats = simulation.getStatistics();
        Weather current = environment.getWeather();
        select(weatherGroup, current);
        pause.setSelected(simulation.isPaused());
        weather.set(current.toString(), "prędkość pojazdów " + Ui.percent(current.getSpeedFactor()));
        weatherLoss.set(Ui.minutes(stats.getLostTime(DelayCause.WEATHER)), "suma z zadań");
        arrivals.set(String.valueOf(stats.getArrivals()),
                "w powietrzu: " + simulation.countAircraft(AircraftStatus.WAITING_TO_LAND));
        long occupied = simulation.getMap().getStands().stream().filter(s -> s.getAircraft() != null).count();
        occupancy.set(occupied + " z " + simulation.getMap().getStands().size(), "z zarezerwowanymi");
        forecast.setText(environment.isAutoWeather()
                ? "Następna zmiana za " + Ui.minutes(environment.getWeatherLeft()) + ": " + environment.getNextWeather()
                : "Pogoda zmieni się tylko ręcznie.");
        trafficInfo.setText("Średnio co " + Ui.minutes(environment.getArrivalInterval())
                + (environment.isAutoTraffic() ? ", następny za " + Ui.minutes(environment.getNextArrival()) : ", wyłączone"));
        refreshStatistics(stats);
    }

    private void refreshStatistics(Statistics stats) {
        List<BarList.Bar> times = new ArrayList<>();
        for (Weather type : Weather.values()) {
            times.add(new BarList.Bar(type.toString(), stats.getWeatherTime(type), Ui.minutes(stats.getWeatherTime(type))));
        }
        weatherTime.setBars(times);
        List<BarList.Bar> states = new ArrayList<>();
        for (AircraftStatus status : AircraftStatus.values()) {
            int count = simulation.countAircraft(status);
            if (status != AircraftStatus.DEPARTED) {
                states.add(new BarList.Bar(status.toString(), count, String.valueOf(count)));
            }
        }
        trafficState.setBars(states);
        int paused = 0;
        for (ServiceTask task : simulation.getScheduler().getActiveTasks()) {
            if (simulation.getHaltCause(task) == DelayCause.WEATHER) {
                paused++;
            }
        }
        impact.setText("Zadania wstrzymane teraz przez pogodę: " + paused
                + "\nŚrednie opóźnienie odlotu: " + Ui.minutes(stats.getAverageDelay())
                + "\nUsterki sprzętu: " + stats.getFaults()
                + "\nZagrożenia na drogach: " + stats.getIncidents());
    }
}
