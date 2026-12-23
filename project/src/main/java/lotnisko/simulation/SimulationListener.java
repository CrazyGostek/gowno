package lotnisko.simulation;

/** Obserwator symulacji - dostaje każde nowe zdarzenie. */
public interface SimulationListener {
    void onEvent(SimulationEvent event);
}
