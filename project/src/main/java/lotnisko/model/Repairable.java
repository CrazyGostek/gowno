package lotnisko.model;

/** Usterka, którą usuwa tylko wysłana ekipa: zagrożenie na drodze albo zepsuty pojazd. */
public interface Repairable {
    String getFaultName();

    boolean needsRepair();

    /** Ile minut pracy ekipy jeszcze potrzeba. */
    double getRepairTime();

    /** Praca ekipy na miejscu. */
    void repair(double minutes);
}
