package lotnisko.simulation;

import lotnisko.model.Aircraft;
import lotnisko.model.AircraftStatus;

import java.util.Random;

/** Symulator ruchu: nowe przyloty. */
public class EnvironmentSimulator {
    /** Średni odstęp między przylotami w minutach. */
    private static final double ARRIVAL_INTERVAL = 12;
    private static final int MAX_WAITING_AIRCRAFT = 4;
    private static final String[] AIRLINES = {"LO", "FR", "W6", "LH", "KL"};
    private static final String[] MODELS = {"A320", "B737", "E195", "A321"};

    private final Simulation simulation;
    private final Random random;

    private double nextArrival = 5;
    private boolean autoTraffic = true;

    EnvironmentSimulator(Simulation simulation, Random random) {
        this.simulation = simulation;
        this.random = random;
    }

    void update(double minutes) {
        if (autoTraffic) {
            nextArrival -= minutes;
            if (nextArrival <= 0) {
                nextArrival = ARRIVAL_INTERVAL * (0.6 + 0.8 * random.nextDouble());
                addArrival();
            }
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

    public void setAutoTraffic(boolean autoTraffic) {
        this.autoTraffic = autoTraffic;
    }
}
