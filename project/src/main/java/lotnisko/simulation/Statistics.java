package lotnisko.simulation;

import lotnisko.model.Aircraft;
import lotnisko.model.ServiceTask;
import lotnisko.model.TaskType;
import lotnisko.model.Weather;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Zbiera dane o opóźnieniach, wąskich gardłach i zdarzeniach. */
public class Statistics {
    /** Odlot do 5 minut po planie uznajemy za punktualny. */
    public static final double PUNCTUAL_LIMIT = 5;

    public record FlightRecord(String flight, double delay, double turnaround) {
    }

    private static class Average {
        private double sum;
        private int count;

        void add(double value) {
            sum += value;
            count++;
        }

        double get() {
            return count == 0 ? 0 : sum / count;
        }
    }

    private final List<FlightRecord> flights = new ArrayList<>();
    private final Map<TaskType, Average> waiting = new EnumMap<>(TaskType.class);
    private final Map<TaskType, Average> durations = new EnumMap<>(TaskType.class);
    private final Map<DelayCause, Double> lostTime = new EnumMap<>(DelayCause.class);
    private final Map<Weather, Double> weatherTime = new EnumMap<>(Weather.class);
    private final Map<String, Integer> restrictionReasons = new LinkedHashMap<>();
    private int arrivals;
    private int dispatches;
    private int replans;
    private int faults;
    private int incidents;
    private double suspensionTime;

    void recordTask(ServiceTask task, double time) {
        waiting.computeIfAbsent(task.getType(), t -> new Average()).add(task.getWaitingTime());
        durations.computeIfAbsent(task.getType(), t -> new Average()).add(time - task.getStartTime());
    }

    void recordDeparture(Aircraft aircraft, double time) {
        flights.add(new FlightRecord(aircraft.getFlight(),
                Math.max(0, time - aircraft.getScheduledDeparture()), time - aircraft.getArrivalTime()));
    }

    void addLostTime(DelayCause cause, double minutes) {
        lostTime.merge(cause, minutes, Double::sum);
    }

    void addWeatherTime(Weather weather, double minutes) {
        weatherTime.merge(weather, minutes, Double::sum);
    }

    void recordRestriction(String reason) {
        restrictionReasons.merge(reason, 1, Integer::sum);
    }

    void addSuspensionTime(double minutes) {
        suspensionTime += minutes;
    }

    void countArrival() {
        arrivals++;
    }

    void countDispatch() {
        dispatches++;
    }

    void countReplan() {
        replans++;
    }

    void countFault() {
        faults++;
    }

    void countIncident() {
        incidents++;
    }

    public double getAverageDelay() {
        return flights.stream().mapToDouble(FlightRecord::delay).average().orElse(0);
    }

    /** Odsetek (0-100) odlotów na czas. */
    public double getPunctuality() {
        if (flights.isEmpty()) {
            return 100;
        }
        long onTime = flights.stream().filter(f -> f.delay() <= PUNCTUAL_LIMIT).count();
        return 100.0 * onTime / flights.size();
    }

    /** Średni czas oczekiwania na rozpoczęcie zadania - pokazuje wąskie gardła. */
    public double getAverageWaiting(TaskType type) {
        Average average = waiting.get(type);
        return average == null ? 0 : average.get();
    }

    public double getAverageDuration(TaskType type) {
        Average average = durations.get(type);
        return average == null ? 0 : average.get();
    }

    public double getLostTime(DelayCause cause) {
        return lostTime.getOrDefault(cause, 0.0);
    }

    public double getWeatherTime(Weather weather) {
        return weatherTime.getOrDefault(weather, 0.0);
    }

    public List<FlightRecord> getFlights() {
        return Collections.unmodifiableList(flights);
    }

    public Map<String, Integer> getRestrictionReasons() {
        return Collections.unmodifiableMap(restrictionReasons);
    }

    public int getArrivals() {
        return arrivals;
    }

    public int getDispatches() {
        return dispatches;
    }

    public int getReplans() {
        return replans;
    }

    public int getFaults() {
        return faults;
    }

    public int getIncidents() {
        return incidents;
    }

    /** Łączny czas (w minutach) zakończonych blokad i wstrzymań. */
    public double getSuspensionTime() {
        return suspensionTime;
    }
}
