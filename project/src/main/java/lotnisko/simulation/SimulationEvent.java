package lotnisko.simulation;

/** Wpis w dzienniku zdarzeń. */
public record SimulationEvent(double time, EventLevel level, String message) {
}
