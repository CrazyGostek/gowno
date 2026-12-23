package lotnisko.gui;

import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Kafelek z jedną ważną liczbą. */
class StatTile extends VBox {
    private final Label value = new Label("-");
    private final Label note = new Label();

    StatTile(String title) {
        Label label = new Label(title);
        label.getStyleClass().add("secondary");
        value.getStyleClass().add("tile-value");
        note.getStyleClass().add("secondary");
        getStyleClass().add("tile");
        getChildren().addAll(label, value, note);
    }

    void set(String newValue, String newNote) {
        value.setText(newValue);
        note.setText(newNote);
    }
}
