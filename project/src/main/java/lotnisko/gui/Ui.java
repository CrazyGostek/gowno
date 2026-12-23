package lotnisko.gui;

import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;

import java.io.IOException;
import java.io.UncheckedIOException;

/** Drobne elementy interfejsu wspólne dla wszystkich okien. */
final class Ui {
    private Ui() {
    }

    /** Wczytuje wygląd z pliku FXML i podłącza do niego kontroler. */
    static <T> T load(String file, Object controller) {
        FXMLLoader loader = new FXMLLoader(Ui.class.getResource("/lotnisko/fxml/" + file));
        loader.setController(controller);
        try {
            return loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Nie można wczytać okna " + file, e);
        }
    }

    static void applyStyle(Scene scene) {
        scene.getStylesheets().add(Ui.class.getResource("/lotnisko/style.css").toExternalForm());
    }
}
