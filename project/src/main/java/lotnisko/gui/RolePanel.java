package lotnisko.gui;

import lotnisko.auth.User;
import lotnisko.simulation.Simulation;
import javafx.scene.layout.VBox;

/**
 * Prawa strona okna. Każdy aktor ma własną klasę pochodną (kontroler)
 * i własny plik FXML z wyglądem w katalogu resources/lotnisko/fxml.
 */
abstract class RolePanel extends VBox {
    protected final Simulation simulation;
    protected final User user;
    protected final MapView mapView;

    protected RolePanel(Simulation simulation, User user, MapView mapView) {
        this.simulation = simulation;
        this.user = user;
        this.mapView = mapView;
    }

    /** Wywoływane kilka razy na sekundę: przepisuje stan symulacji na ekran. */
    abstract void refresh();

    /** Sprzątanie po wylogowaniu. */
    void onLogout() {
    }
}
