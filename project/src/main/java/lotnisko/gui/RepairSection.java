package lotnisko.gui;

import lotnisko.model.Incident;
import lotnisko.model.Repairable;
import lotnisko.model.ServiceCar;
import lotnisko.model.VehicleStatus;
import lotnisko.simulation.DispatchException;
import lotnisko.simulation.RepairService;
import lotnisko.simulation.Simulation;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;
import java.util.function.Predicate;

/** Lista usterek; ekipę techniczną może z niej wysłać tylko koordynator, inne role widzą postęp. */
public class RepairSection extends VBox {
    @FXML
    private ListView<Repairable> list;
    @FXML
    private Label info;
    @FXML
    private Button sendButton;

    private RepairService repairs;
    private Predicate<Repairable> filter;
    private boolean canSend;
    private String error = "";

    public RepairSection() {
        Ui.load("repair_section.fxml", this);
    }

    /** Podłącza symulację; bez tego lista jest pusta. */
    void connect(Simulation simulation, MapView mapView, boolean canSend, Predicate<Repairable> filter,
                 Consumer<Repairable> onSelect) {
        this.repairs = simulation.getRepairService();
        this.canSend = canSend;
        this.filter = filter;
        sendButton.setVisible(canSend);
        sendButton.setManaged(canSend);
        Ui.setCells(list, Repairable::getFaultName, this::detail);
        list.getSelectionModel().selectedItemProperty().addListener((o, old, fault) -> {
            error = "";
            if (fault != null) {
                mapView.setSelected(fault instanceof Incident incident ? incident.getRoad() : fault);
                onSelect.accept(fault);
            }
            refresh();
        });
    }

    private String detail(Repairable fault) {
        ServiceCar crew = repairs.getCrew(fault);
        if (crew == null) {
            return canSend ? "▲ Nikt nie jest wysłany" : "▲ Czeka, aż koordynator wyśle ekipę";
        }
        return crew.getStatus() == VehicleStatus.WORKING
                ? "Naprawia " + crew.getCode() + ", jeszcze " + Ui.minutes(Math.max(1, fault.getRepairTime()))
                : "Jedzie " + crew.getCode();
    }

    @FXML
    private void send() {
        Repairable fault = list.getSelectionModel().getSelectedItem();
        if (fault == null) {
            return;
        }
        try {
            repairs.send(fault);
            error = "";
        } catch (DispatchException e) {
            error = "✕ " + e.getMessage();
        }
        refresh();
    }

    void refresh() {
        Ui.sync(list, repairs.getFaults().stream().filter(filter).toList());
        if (!canSend) {
            info.setText("Ekipę techniczną wysyła koordynator.");
            return;
        }
        Repairable fault = list.getSelectionModel().getSelectedItem();
        long free = repairs.getCrews().stream().filter(ServiceCar::isAvailable).count();
        sendButton.setDisable(fault == null || repairs.getCrew(fault) != null || free == 0);
        String crews = "Wolne ekipy: " + free + " z " + repairs.getCrews().size() + ".";
        info.setText(!error.isEmpty() ? error
                : fault == null && !list.getItems().isEmpty() ? crews + " Wybierz usterkę z listy." : crews);
    }
}
