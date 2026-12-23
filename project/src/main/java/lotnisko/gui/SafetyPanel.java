package lotnisko.gui;

import lotnisko.auth.User;
import lotnisko.model.*;
import lotnisko.simulation.DelayCause;
import lotnisko.simulation.Simulation;
import lotnisko.simulation.Statistics;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Służby Bezpieczeństwa: blokady, wstrzymanie obsługi i wznowienie po kontroli. */
class SafetyPanel extends RolePanel {
    private final StatTile blocks = new StatTile("Blokady dróg i stanowisk");
    private final StatTile holds = new StatTile("Wstrzymane obsługi");
    private final StatTile open = new StatTile("Otwarte zgłoszenia");
    private final StatTile lost = new StatTile("Postój przez blokady");

    private final RepairSection repairs;
    private final ComboBox<Restrictable> targetBox = new ComboBox<>();
    private final ComboBox<String> reasonBox = new ComboBox<>();
    private final Button restrictButton = Ui.button("Zablokuj", this::restrict);

    private final ListView<Restrictable> restrictedList;
    private final CheckBox areaClear = new CheckBox("Teren wolny od ludzi i przeszkód");
    private final CheckBox surfaceChecked = new CheckBox("Nawierzchnia i sprzęt sprawdzone");
    private final CheckBox crewInformed = new CheckBox("Obsługa poinformowana o wznowieniu");
    private final Label controlInfo = Ui.secondary("");
    private final Button releaseButton = Ui.primary("Wznów po kontroli", this::release);

    private final BarList current = new BarList("Nie ma teraz żadnych blokad.");
    private final BarList reasons = new BarList("Nie było jeszcze blokad.");
    private final Label summary = Ui.secondary("");

    SafetyPanel(Simulation simulation, User user, MapView mapView) {
        super(simulation, user, mapView);
        repairs = new RepairSection(simulation, mapView, false, fault -> fault instanceof Incident,
                fault -> targetBox.setValue(((Incident) fault).getRoad()));
        restrictedList = Ui.list(110, "Nic nie jest zablokowane.", Restrictable::getName,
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
        for (CheckBox box : List.of(areaClear, surfaceChecked, crewInformed)) {
            box.setOnAction(e -> refreshControl());
        }
        targetBox.setPromptText("Kliknij na mapie albo wybierz z listy");
        targetBox.setMaxWidth(Double.MAX_VALUE);
        targetBox.valueProperty().addListener((o, old, item) -> {
            mapView.setSelected(item);
            refreshTarget();
        });
        reasonBox.getItems().setAll("Rozlane paliwo", "Ciało obce na drodze", "Osoba w strefie zakazanej",
                "Podejrzany bagaż", "Pożar lub dym", "Uszkodzona nawierzchnia", "Kontrola rutynowa");
        reasonBox.getSelectionModel().selectFirst();
        reasonBox.setMaxWidth(Double.MAX_VALUE);
        restrictButton.getStyleClass().add("danger");

        mapView.setSelection(Set.of(Road.class, Stand.class, Aircraft.class), item -> {
            Restrictable target = (Restrictable) item;
            if (target.isRestricted()) {
                restrictedList.getSelectionModel().select(target);
            } else if (targetBox.getItems().contains(target)) {
                targetBox.setValue(target);
            }
        });

        VBox actions = new VBox(
                section("Zgłoszone zagrożenia", repairs),
                section("Blokada lub wstrzymanie obsługi",
                        Ui.secondary("Wybierz drogę, stanowisko, obsługę samolotu albo całą płytę."),
                        targetBox, reasonBox, restrictButton),
                section("Wznowienie po kontroli", restrictedList, areaClear, surfaceChecked, crewInformed,
                        controlInfo, releaseButton));
        VBox statistics = new VBox(
                section("Trwające blokady", Ui.secondary("Czas od założenia blokady"), current),
                section("Powody blokad", Ui.secondary("Liczba blokad od początku zmiany"), reasons),
                section("Podsumowanie zmiany", summary));
        build(new StatTile[]{blocks, holds, open, lost}, actions, statistics);
        refresh();
    }

    private void restrict() {
        Restrictable target = targetBox.getValue();
        if (target != null && !target.isRestricted()) {
            simulation.restrict(target, reasonBox.getValue());
            refresh();
            restrictedList.getSelectionModel().select(target);
        }
    }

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
