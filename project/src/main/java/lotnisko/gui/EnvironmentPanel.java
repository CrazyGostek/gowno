package lotnisko.gui;

import lotnisko.auth.User;
import lotnisko.model.*;
import lotnisko.simulation.DelayCause;
import lotnisko.simulation.EnvironmentSimulator;
import lotnisko.simulation.Simulation;
import lotnisko.simulation.Statistics;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Symulator Pogody i Ruchu: steruje warunkami, przylotami, incydentami i tempem symulacji. */
class EnvironmentPanel extends RolePanel {
    private final EnvironmentSimulator environment;

    private final StatTile weather = new StatTile("Pogoda");
    private final StatTile weatherLoss = new StatTile("Postój przez pogodę");
    private final StatTile arrivals = new StatTile("Przyloty");
    private final StatTile occupancy = new StatTile("Zajęte stanowiska");

    private final Map<Weather, ToggleButton> weatherButtons = new EnumMap<>(Weather.class);
    private final Label forecast = Ui.secondary("");
    private final Label trafficInfo = Ui.secondary("");
    private final ComboBox<Road> roadBox = new ComboBox<>();
    private final ComboBox<String> hazardBox = new ComboBox<>();
    private final ToggleButton pause = new ToggleButton("Pauza");

    private final BarList weatherTime = new BarList("Symulacja dopiero się zaczyna.");
    private final BarList trafficState = new BarList("Brak samolotów.");
    private final Label impact = Ui.secondary("");

    EnvironmentPanel(Simulation simulation, User user, MapView mapView) {
        super(simulation, user, mapView);
        environment = simulation.getEnvironment();

        HBox weatherRow = new HBox(6);
        ToggleGroup weatherGroup = new ToggleGroup();
        for (Weather type : Weather.values()) {
            ToggleButton button = new ToggleButton(type.toString());
            button.setToggleGroup(weatherGroup);
            button.setOnAction(e -> {
                environment.setWeather(type);
                refresh();
            });
            weatherButtons.put(type, button);
            weatherRow.getChildren().add(button);
        }

        Slider interval = new Slider(5, 30, environment.getArrivalInterval());
        interval.setMajorTickUnit(5);
        interval.setShowTickMarks(true);
        interval.setShowTickLabels(true);
        interval.valueProperty().addListener((o, old, value) -> {
            environment.setArrivalInterval(value.doubleValue());
            refresh();
        });

        roadBox.getItems().setAll(simulation.getMap().getRoads());
        roadBox.setPromptText("Kliknij drogę na mapie albo wybierz z listy");
        roadBox.setMaxWidth(Double.MAX_VALUE);
        roadBox.valueProperty().addListener((o, old, road) -> mapView.setSelected(road));
        hazardBox.getItems().setAll(EnvironmentSimulator.getHazardTypes());
        hazardBox.getSelectionModel().selectFirst();
        hazardBox.setMaxWidth(Double.MAX_VALUE);
        mapView.setSelection(Set.of(Road.class), item -> roadBox.setValue((Road) item));

        HBox speedRow = new HBox(6);
        ToggleGroup speedGroup = new ToggleGroup();
        for (int speed : new int[]{1, 2, 4, 8}) {
            ToggleButton button = new ToggleButton("x" + speed);
            button.setToggleGroup(speedGroup);
            button.setSelected(simulation.getSpeed() == speed);
            button.setOnAction(e -> {
                button.setSelected(true);
                simulation.setSpeed(speed);
            });
            speedRow.getChildren().add(button);
        }
        pause.setOnAction(e -> simulation.setPaused(pause.isSelected()));
        speedRow.getChildren().add(pause);

        VBox actions = new VBox(
                section("Pogoda", weatherRow, forecast,
                        Ui.checkBox("Zmieniaj pogodę automatycznie", environment.isAutoWeather(),
                                environment::setAutoWeather)),
                section("Ruch lotniczy", trafficInfo, interval,
                        Ui.checkBox("Generuj przyloty automatycznie", environment.isAutoTraffic(),
                                environment::setAutoTraffic),
                        Ui.button("Dodaj przylot teraz", () -> {
                            environment.addArrival();
                            refresh();
                        })),
                section("Incydenty", Ui.checkBox("Losowe usterki i zagrożenia", environment.isRandomIncidents(),
                                environment::setRandomIncidents), roadBox, hazardBox,
                        Ui.button("Wywołaj zagrożenie na drodze", this::createHazard)),
                section("Tempo symulacji", speedRow));
        VBox statistics = new VBox(
                section("Czas trwania pogody", weatherTime),
                section("Samoloty według stanu", trafficState),
                section("Skutki dla obsługi", impact));
        build(new StatTile[]{weather, weatherLoss, arrivals, occupancy}, actions, statistics);
        refresh();
    }

    private void createHazard() {
        if (roadBox.getValue() != null) {
            simulation.reportIncident(roadBox.getValue(), hazardBox.getValue());
        }
    }

    @Override
    void refresh() {
        Statistics stats = simulation.getStatistics();
        Weather current = environment.getWeather();
        weatherButtons.get(current).setSelected(true);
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
