package lotnisko.gui;

import lotnisko.auth.User;
import lotnisko.model.*;
import lotnisko.simulation.DelayCause;
import lotnisko.simulation.Simulation;
import lotnisko.simulation.Statistics;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Służby Bezpieczeństwa: blokady, wstrzymanie obsługi i wznowienie po kontroli. */
class SafetyPanel extends RolePanel {
    @FXML
    private StatTile blocks;
    @FXML
    private StatTile holds;
    @FXML
    private StatTile open;
    @FXML
    private StatTile lost;
    @FXML
    private RepairSection repairs;
    @FXML
    private ComboBox<Restrictable> targetBox;
    @FXML
    private ComboBox<String> reasonBox;
    @FXML
    private Button restrictButton;
    @FXML
    private ListView<Restrictable> restrictedList;
    @FXML
    private CheckBox areaClear;
    @FXML
    private CheckBox surfaceChecked;
    @FXML
    private CheckBox crewInformed;
    @FXML
    private Label controlInfo;
    @FXML
    private Button releaseButton;
    @FXML
    private BarList current;
    @FXML
    private BarList reasons;
    @FXML
    private Label summary;

    SafetyPanel(Simulation simulation, User user, MapView mapView) {
        super(simulation, user, mapView);
        Ui.load("safety_panel.fxml", this);
        repairs.connect(simulation, mapView, false, fault -> fault instanceof Incident,
                fault -> targetBox.setValue(((Incident) fault).getRoad()));
        Ui.setCells(restrictedList, Restrictable::getName,
                item -> item.getReason() + ", od " + Ui.minutes(simulation.getTime() - item.getRestrictedSince()));
        restrictedList.getSelectionModel().selectedItemProperty().addListener((o, old, item) -> {
            areaClear.setSelected(false);
            surfaceChecked.setSelected(false);
            crewInformed.setSelected(false);
            if (item != null) {
                mapView.setSelected(item);
            }
            refreshControl();
        });
        targetBox.valueProperty().addListener((o, old, item) -> {
            mapView.setSelected(item);
            refreshTarget();
        });
        reasonBox.getSelectionModel().selectFirst();

        mapView.setSelection(Set.of(Road.class, Stand.class, Aircraft.class), item -> {
            Restrictable target = (Restrictable) item;
            if (target.isRestricted()) {
                restrictedList.getSelectionModel().select(target);
            } else if (targetBox.getItems().contains(target)) {
                targetBox.setValue(target);
            }
        });

        refresh();
    }

    @FXML
    private void restrict() {
        Restrictable target = targetBox.getValue();
        if (target != null && !target.isRestricted()) {
            simulation.restrict(target, reasonBox.getValue());
            refresh();
            restrictedList.getSelectionModel().select(target);
        }
    }

    @FXML
    private void release() {
        Restrictable target = restrictedList.getSelectionModel().getSelectedItem();
        if (target != null) {
            simulation.release(target);
            refresh();
        }
    }

    private void refreshTarget() {
        Restrictable target = targetBox.getValue();
        boolean service = target instanceof Aircraft || target instanceof Apron;
        restrictButton.setText(service ? "Wstrzymaj obsługę" : "Zablokuj");
        restrictButton.setDisable(target == null || target.isRestricted());
    }

    /** Wznowić można dopiero po odhaczeniu całej kontroli i usunięciu zagrożenia przez ekipę. */
    @FXML
    private void refreshControl() {
        Restrictable target = restrictedList.getSelectionModel().getSelectedItem();
        boolean checked = areaClear.isSelected() && surfaceChecked.isSelected() && crewInformed.isSelected();
        Incident hazard = null;
        for (Incident incident : simulation.getIncidents()) {
            if (incident.getRoad() == target && incident.needsRepair()) {
                hazard = incident;
            }
        }
        for (CheckBox box : List.of(areaClear, surfaceChecked, crewInformed)) {
            box.setDisable(target == null);
        }
        releaseButton.setDisable(target == null || !checked || hazard != null);
        if (target == null) {
            controlInfo.setText("Wybierz blokadę, którą chcesz skontrolować.");
        } else if (hazard != null) {
            controlInfo.setText(simulation.getRepairService().getCrew(hazard) == null
                    ? "▲ Zagrożenie czeka na ekipę od koordynatora." : "▲ Ekipa zajmuje się zagrożeniem.");
        } else {
            controlInfo.setText(checked ? "✓ Kontrola zakończona." : "Potwierdź wszystkie punkty kontroli.");
        }
    }

    @Override
    void refresh() {
        List<Restrictable> restricted = simulation.getRestricted();
        long places = restricted.stream().filter(r -> r instanceof Road || r instanceof Stand).count();
        long services = restricted.size() - places;
        long unsecured = simulation.getIncidents().stream().filter(i -> !i.getRoad().isRestricted()).count();
        blocks.set(String.valueOf(places), "aktywne teraz");
        holds.set(String.valueOf(services), "aktywne teraz");
        open.set(String.valueOf(simulation.getIncidents().size()), "niezabezpieczone: " + unsecured);
        lost.set(Ui.minutes(simulation.getStatistics().getLostTime(DelayCause.SAFETY)), "suma z zadań");

        List<Restrictable> targets = new ArrayList<>();
        targets.add(simulation.getMap().getApron());
        targets.addAll(simulation.getMap().getStands());
        simulation.getAircraft().stream().filter(Aircraft::isAtStand).forEach(targets::add);
        targets.addAll(simulation.getMap().getRoads());
        Ui.sync(targetBox, targets);
        repairs.refresh();
        Ui.sync(restrictedList, restricted);
        refreshTarget();
        refreshControl();
        refreshStatistics(restricted);
    }

    private void refreshStatistics(List<Restrictable> restricted) {
        Statistics stats = simulation.getStatistics();
        List<BarList.Bar> active = new ArrayList<>();
        for (Restrictable item : restricted) {
            double minutes = simulation.getTime() - item.getRestrictedSince();
            active.add(new BarList.Bar(item.getName(), minutes, Ui.minutes(minutes)));
        }
        current.setBars(active);
        List<BarList.Bar> counts = new ArrayList<>();
        stats.getRestrictionReasons().forEach((reason, count) ->
                counts.add(new BarList.Bar(reason, count, String.valueOf(count))));
        reasons.setBars(counts);
        summary.setText("Zgłoszone zagrożenia: " + stats.getIncidents()
                + "\nŁączny czas zakończonych blokad: " + Ui.minutes(stats.getSuspensionTime())
                + "\nPostój z braku przejazdu: " + Ui.minutes(stats.getLostTime(DelayCause.NO_ROUTE)));
    }
}
