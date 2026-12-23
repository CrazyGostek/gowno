package lotnisko.gui;

import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Kafelek z jedną ważną liczbą; tytuł jest ustawiany w pliku FXML. */
public class StatTile extends VBox {
    private final Label title = new Label();
    private final Label value = new Label("-");
    private final Label note = new Label();

    public StatTile() {
        title.getStyleClass().add("secondary");
        value.getStyleClass().add("tile-value");
        note.getStyleClass().add("secondary");
        getStyleClass().add("tile");
        getChildren().addAll(title, value, note);
    }

    public String getTitle() {
        return title.getText();
    }

    public void setTitle(String newTitle) {
        title.setText(newTitle);
    }

    void set(String newValue, String newNote) {
        value.setText(newValue);
        note.setText(newNote);
    }
}
