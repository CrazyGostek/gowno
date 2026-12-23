package lotnisko.gui;

import lotnisko.model.AirportMap;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** Pokazuje mapę płyty lotniska w oknie. */
public class AirportApp extends Application {
    @Override
    public void start(Stage stage) {
        stage.setTitle("Lotnisko - mapa płyty");
        stage.setScene(new Scene(new MapView(new AirportMap()), 1200, 700));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
