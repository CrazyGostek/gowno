package lotnisko.gui;

import lotnisko.simulation.Simulation;
import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.stage.Stage;

/** Uruchamia symulację i pokazuje ją w oknie. */
public class AirportApp extends Application {
    /** Ile minut symulacji mija w ciągu sekundy. */
    private static final double MINUTES_PER_SECOND = 0.6;

    private final Simulation simulation = new Simulation();

    @Override
    public void start(Stage stage) {
        simulation.populate();
        DashboardWindow window = new DashboardWindow(simulation, stage);
        window.show();
        new AnimationTimer() {
            private long last;

            @Override
            public void handle(long now) {
                double seconds = last == 0 ? 0 : Math.min(0.1, (now - last) / 1e9);
                last = now;
                simulation.tick(seconds * MINUTES_PER_SECOND);
                window.drawMap(seconds);
                window.refresh();
            }
        }.start();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
