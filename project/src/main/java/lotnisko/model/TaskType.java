package lotnisko.model;

import java.util.List;

/** Rodzaj czynności przy samolocie, jej norma czasowa i zależności. */
public enum TaskType {
    DEBOARDING("Wysiadanie pasażerów", 6),
    UNLOADING("Rozładunek bagażu", 7),
    CATERING("Catering", 7, DEBOARDING),
    REFUELING("Tankowanie", 9, DEBOARDING),
    LOADING("Załadunek bagażu", 7, UNLOADING),
    BOARDING("Wsiadanie pasażerów", 8, DEBOARDING, CATERING, REFUELING),
    DEICING("Odladzanie", 5, BOARDING, LOADING),
    PUSHBACK("Wypychanie samolotu", 4,
            DEBOARDING, UNLOADING, CATERING, REFUELING, LOADING, BOARDING, DEICING);

    private final String label;
    private final double duration;
    private final List<TaskType> requires;

    TaskType(String label, double duration, TaskType... requires) {
        this.label = label;
        this.duration = duration;
        this.requires = List.of(requires);
    }

    /** Norma czasowa w minutach. */
    public double getDuration() {
        return duration;
    }

    /** Czynności, które muszą być zakończone wcześniej (jeśli są w planie). */
    public List<TaskType> getRequires() {
        return requires;
    }

    @Override
    public String toString() {
        return label;
    }
}
