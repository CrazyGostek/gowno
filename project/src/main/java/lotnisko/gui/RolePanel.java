package lotnisko.gui;

import lotnisko.auth.User;
import lotnisko.simulation.Simulation;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Prawa strona okna: najważniejsze liczby na górze, a pod nimi zakładki
 * "Działania" i "Statystyki". Każdy aktor ma własną klasę pochodną.
 */
abstract class RolePanel extends VBox {
    protected final Simulation simulation;
    protected final User user;
    protected final MapView mapView;

    protected RolePanel(Simulation simulation, User user, MapView mapView) {
        this.simulation = simulation;
        this.user = user;
        this.mapView = mapView;
        getStyleClass().add("role-panel");
        setPrefWidth(410);
        setMinWidth(410);
        setMaxWidth(410);
    }

    protected void build(StatTile[] tiles, VBox actions, VBox statistics) {
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(50);
            grid.getColumnConstraints().add(column);
        }
        for (int i = 0; i < tiles.length; i++) {
            grid.add(tiles[i], i % 2, i / 2);
        }
        TabPane tabs = new TabPane(tab("Działania", actions), tab("Statystyki", statistics));
        VBox.setVgrow(tabs, Priority.ALWAYS);
        getChildren().addAll(grid, tabs);
    }

    private Tab tab(String title, VBox content) {
        content.getStyleClass().add("tab-body");
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        Tab tab = new Tab(title, scroll);
        tab.setClosable(false);
        return tab;
    }

    protected static VBox section(String title, Node... content) {
        VBox box = new VBox(8, Ui.header(title));
        box.getChildren().addAll(content);
        box.getStyleClass().add("section");
        return box;
    }

    /** Wywoływane kilka razy na sekundę: przepisuje stan symulacji na ekran. */
    abstract void refresh();

    /** Sprzątanie po wylogowaniu. */
    void onLogout() {
    }
}
