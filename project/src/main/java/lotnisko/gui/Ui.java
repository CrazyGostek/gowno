package lotnisko.gui;

import javafx.collections.ObservableList;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** Drobne elementy interfejsu wspólne dla wszystkich paneli. */
final class Ui {
    private Ui() {
    }

    static void applyStyle(Scene scene) {
        scene.getStylesheets().add(Ui.class.getResource("/lotnisko/style.css").toExternalForm());
    }

    static Label header(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("section-title");
        return label;
    }

    static Label secondary(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("secondary");
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    static Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setOnAction(e -> action.run());
        return button;
    }

    static Button primary(String text, Runnable action) {
        Button button = button(text, action);
        button.getStyleClass().add("primary");
        return button;
    }

    static CheckBox checkBox(String text, boolean selected, Consumer<Boolean> action) {
        CheckBox box = new CheckBox(text);
        box.setSelected(selected);
        box.setOnAction(e -> action.accept(box.isSelected()));
        return box;
    }

    static Region spacer() {
        Region region = new Region();
        HBox.setHgrow(region, Priority.ALWAYS);
        return region;
    }

    /** Lista z dwoma wierszami tekstu w każdej pozycji. */
    static <T> ListView<T> list(double height, String empty, Function<T, String> title, Function<T, String> detail) {
        ListView<T> list = new ListView<>();
        list.setPrefHeight(height);
        list.setMinHeight(height);
        list.setPlaceholder(secondary(empty));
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
        return list;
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
