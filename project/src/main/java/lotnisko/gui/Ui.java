package lotnisko.gui;

import javafx.collections.ObservableList;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.function.Function;

/** Drobne elementy interfejsu wspólne dla wszystkich paneli. */
final class Ui {
    private Ui() {
    }

    /**
     * Wczytuje wygląd z pliku FXML i podłącza do niego kontroler. Panele, które same są
     * elementami okna, stają się korzeniem swojego pliku (fx:root).
     */
    static <T> T load(String file, Object controller) {
        FXMLLoader loader = new FXMLLoader(Ui.class.getResource("/lotnisko/fxml/" + file));
        loader.setController(controller);
        if (controller instanceof Node) {
            loader.setRoot(controller);
        }
        try {
            return loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Nie można wczytać okna " + file, e);
        }
    }

    static void applyStyle(Scene scene) {
        scene.getStylesheets().add(Ui.class.getResource("/lotnisko/style.css").toExternalForm());
    }

    static Label secondary(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("secondary");
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    /** Dwa wiersze tekstu w każdej pozycji listy. */
    static <T> void setCells(ListView<T> list, Function<T, String> title, Function<T, String> detail) {
        list.setCellFactory(view -> new ListCell<>() {
            private final Label first = new Label();
            private final Label second = new Label();
            private final VBox box = new VBox(1, first, second);

            {
                second.getStyleClass().add("secondary");
                box.setMinWidth(0);
                setPrefWidth(0);
            }

            @Override
            protected void updateItem(T item, boolean isEmpty) {
                super.updateItem(item, isEmpty);
                if (isEmpty || item == null) {
                    setGraphic(null);
                } else {
                    first.setText(title.apply(item));
                    second.setText(detail.apply(item));
                    setGraphic(box);
                }
            }
        });
    }

    /** Podmienia pozycje listy tylko przy zmianie i zachowuje zaznaczenie. */
    static <T> void sync(ListView<T> list, List<T> current) {
        if (!list.getItems().equals(current)) {
            T selected = list.getSelectionModel().getSelectedItem();
            replace(list.getItems(), current);
            list.getSelectionModel().clearSelection();
            if (selected != null && current.contains(selected)) {
                list.getSelectionModel().select(selected);
            }
        }
        list.refresh();
    }

    static <T> void sync(ComboBox<T> box, List<T> current) {
        if (!box.isShowing() && !box.getItems().equals(current)) {
            T selected = box.getValue();
            replace(box.getItems(), current);
            box.setValue(current.contains(selected) ? selected : null);
        }
    }

    private static <T> void replace(ObservableList<T> items, List<T> current) {
        items.setAll(List.copyOf(current));
    }

    static String minutes(double value) {
        return Math.round(value) + " min";
    }

    static String percent(double fraction) {
        return Math.round(100 * fraction) + "%";
    }
}
