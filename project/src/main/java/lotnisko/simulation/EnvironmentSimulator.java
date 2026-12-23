package lotnisko.simulation;

import lotnisko.model.Aircraft;
import lotnisko.model.AircraftStatus;
import lotnisko.model.Road;
import lotnisko.model.Vehicle;
import lotnisko.model.VehicleStatus;
import lotnisko.model.Weather;

import java.util.List;
import java.util.Random;

/** Symulator pogody i ruchu: zmiany pogody, przyloty i losowe incydenty. */
public class EnvironmentSimulator {
    private static final int MAX_WAITING_AIRCRAFT = 4;
    private static final double FAULT_CHANCE = 0.0025;
    private static final double INCIDENT_CHANCE = 0.012;
    private static final String[] AIRLINES = {"LO", "FR", "W6", "LH", "KL"};
    private static final String[] MODELS = {"A320", "B737", "E195", "A321"};
    private static final List<String> FAULTS =
            List.of("Awaria hydrauliki", "Przebita opona", "Awaria silnika", "Usterka hamulców");
    private static final List<String> HAZARDS =
            List.of("Rozlane paliwo", "Ciało obce na drodze", "Rozsypany bagaż", "Uszkodzona nawierzchnia");

    private final Simulation simulation;
    private final Random random;

    private Weather weather = Weather.CLEAR;
    private Weather nextWeather = Weather.RAIN;
    private double weatherLeft = 40;
    private double nextArrival = 5;
    private double arrivalInterval = 12;
    private boolean autoWeather = true;
    private boolean autoTraffic = true;
    private boolean randomIncidents = true;

    EnvironmentSimulator(Simulation simulation, Random random) {
        this.simulation = simulation;
        this.random = random;
    }

    void update(double minutes) {
        simulation.getStatistics().addWeatherTime(weather, minutes);
        if (autoWeather) {
            weatherLeft -= minutes;
            if (weatherLeft <= 0) {
                setWeather(nextWeather);
            }
        }
        if (autoTraffic) {
            nextArrival -= minutes;
            if (nextArrival <= 0) {
                nextArrival = arrivalInterval * (0.6 + 0.8 * random.nextDouble());
                addArrival();
            }
        }
        if (randomIncidents) {
            createIncidents(minutes);
        }
    }

    /** Zmienia pogodę teraz i losuje prognozę na później. */
    public void setWeather(Weather newWeather) {
        Weather old = weather;
        weather = newWeather;
        if (newWeather == Weather.CLEAR) {
            weatherLeft = 35 + random.nextInt(30);
            Weather[] bad = {Weather.RAIN, Weather.STORM, Weather.ICE};
            nextWeather = bad[random.nextInt(bad.length)];
        } else {
            weatherLeft = 15 + random.nextInt(12);
            nextWeather = Weather.CLEAR;
        }
        if (old != newWeather) {
            simulation.onWeatherChanged(old, newWeather);
        }
    }

    /** Nowy samolot zgłasza się do lądowania; zwraca false, gdy kolejka jest pełna. */
    public boolean addArrival() {
        if (simulation.countAircraft(AircraftStatus.WAITING_TO_LAND) >= MAX_WAITING_AIRCRAFT) {
            simulation.log(EventLevel.WARNING, "Kolejka do lądowania jest pełna - przylot przekierowany");
            return false;
        }
        simulation.addAircraft(createAircraft());
        return true;
    }

    Aircraft createAircraft() {
        String flight = AIRLINES[random.nextInt(AIRLINES.length)] + " " + (100 + random.nextInt(900));
        return new Aircraft(flight, MODELS[random.nextInt(MODELS.length)]);
    }

    private void createIncidents(double minutes) {
        for (Vehicle vehicle : simulation.getVehicles()) {
            if (vehicle.getStatus() == VehicleStatus.WORKING && random.nextDouble() < FAULT_CHANCE * minutes) {
                simulation.reportFault(vehicle, FAULTS.get(random.nextInt(FAULTS.size())));
            }
        }
        if (random.nextDouble() < INCIDENT_CHANCE * minutes) {
            List<Road> roads = simulation.getMap().getRoads();
            simulation.reportIncident(roads.get(random.nextInt(roads.size())),
                    HAZARDS.get(random.nextInt(HAZARDS.size())));
        }
    }

    public static List<String> getFaultTypes() {
        return FAULTS;
    }

    public static List<String> getHazardTypes() {
        return HAZARDS;
    }

    public Weather getWeather() {
        return weather;
    }

    public Weather getNextWeather() {
        return nextWeather;
    }

    public double getWeatherLeft() {
        return weatherLeft;
    }

    public double getNextArrival() {
        return nextArrival;
    }

    public double getArrivalInterval() {
        return arrivalInterval;
    }

    public void setArrivalInterval(double arrivalInterval) {
        this.arrivalInterval = arrivalInterval;
        nextArrival = Math.min(nextArrival, arrivalInterval);
    }

    public boolean isAutoWeather() {
        return autoWeather;
    }

    public void setAutoWeather(boolean autoWeather) {
        this.autoWeather = autoWeather;
    }

    public boolean isAutoTraffic() {
        return autoTraffic;
    }

    public void setAutoTraffic(boolean autoTraffic) {
        this.autoTraffic = autoTraffic;
    }

    public boolean isRandomIncidents() {
        return randomIncidents;
    }

    public void setRandomIncidents(boolean randomIncidents) {
        this.randomIncidents = randomIncidents;
    }
}
