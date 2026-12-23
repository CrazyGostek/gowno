package lotnisko.gui;

import lotnisko.auth.LoginService;
import lotnisko.auth.User;
import lotnisko.simulation.Simulation;
import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;

/**
 * Jedna symulacja i wiele okien: każda zalogowana osoba ma własne okno
 * dopasowane do swojej roli, a wszystkie pokazują tę samą płytę.
 */
public class AirportApp extends Application {
    /** Ile minut symulacji mija w ciągu sekundy przy tempie x1. */
    private static final double MINUTES_PER_SECOND = 0.6;
    private static final double PANEL_REFRESH_SECONDS = 0.3;

    private final Simulation simulation = new Simulation();
    private final LoginService loginService = new LoginService();
    private final List<DashboardWindow> dashboards = new ArrayList<>();
    private LoginWindow loginWindow;

    @Override
    public void start(Stage stage) {
        simulation.populate();
        showLogin();
        new AnimationTimer() {
            private long last;
            private double sinceRefresh;

            @Override
            public void handle(long now) {
                double seconds = last == 0 ? 0 : Math.min(0.1, (now - last) / 1e9);
                last = now;
                if (dashboards.isEmpty()) {
                    return;
                }
                simulation.tick(seconds * MINUTES_PER_SECOND);
                sinceRefresh += seconds;
                boolean refreshPanels = sinceRefresh >= PANEL_REFRESH_SECONDS;
                if (refreshPanels) {
                    sinceRefresh = 0;
                }
                for (DashboardWindow dashboard : dashboards) {
                    dashboard.drawMap(seconds);
                    if (refreshPanels) {
                        dashboard.refresh();
                    }
                }
            }
        }.start();
    }

    void showLogin() {
        if (loginWindow == null) {
            loginWindow = new LoginWindow(this, loginService);
        }
        loginWindow.show();
    }

    void openDashboard(User user) {
        DashboardWindow dashboard = new DashboardWindow(this, simulation, user);
        dashboards.add(dashboard);
        dashboard.show();
    }

    /** Wylogowanie; po zamknięciu ostatniego okna wraca ekran logowania. */
    void closeDashboard(DashboardWindow dashboard) {
        if (!dashboards.contains(dashboard)) {
            return;
        }
        List<DashboardWindow> remaining = new ArrayList<>(dashboards);
        remaining.remove(dashboard);
        dashboards.clear();
        dashboards.addAll(remaining);
        loginService.logout(dashboard.getUser());
        if (dashboards.isEmpty()) {
            showLogin();
        }
        dashboard.close();
    }

    Simulation getSimulation() {
        return simulation;
    }

    List<DashboardWindow> getDashboards() {
        return dashboards;
    }

    LoginWindow getLoginWindow() {
        return loginWindow;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
