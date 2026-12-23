package lotnisko.model;

/** Cała płyta - jej wstrzymanie zatrzymuje obsługę wszystkich samolotów. */
public class Apron extends Restrictable {
    @Override
    public String getName() {
        return "Cała płyta";
    }
}
