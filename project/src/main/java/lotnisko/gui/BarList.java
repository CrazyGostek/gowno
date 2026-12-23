package lotnisko.gui;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

/** Wykres słupkowy poziomy: podpis, słupek i wartość w jednym wierszu. */
public class BarList extends VBox {
    private static final double LABEL_WIDTH = 150;
    private static final double BAR_WIDTH = 115;

    record Bar(String label, double value, String text) {
    }

    private static class Row extends HBox {
        private final Label label = new Label();
        private final Region bar = new Region();
        private final Label value = new Label();
        private final Tooltip tooltip = new Tooltip();

        Row() {
            super(8);
            setAlignment(Pos.CENTER_LEFT);
            label.setMinWidth(LABEL_WIDTH);
            label.setMaxWidth(LABEL_WIDTH);
            label.getStyleClass().add("secondary");
            StackPane track = new StackPane(bar);
            track.setAlignment(Pos.CENTER_LEFT);
            track.setMinWidth(BAR_WIDTH);
            track.setMaxWidth(BAR_WIDTH);
            bar.getStyleClass().add("chart-bar");
            value.setMinWidth(Region.USE_PREF_SIZE);
            getChildren().addAll(label, track, value);
            Tooltip.install(this, tooltip);
        }

        void set(Bar data, double max) {
            double width = max <= 0 ? 0 : BAR_WIDTH * data.value() / max;
            label.setText(data.label());
            value.setText(data.text());
            tooltip.setText(data.label() + ": " + data.text());
            bar.setMaxWidth(width);
            bar.setVisible(width >= 1);
        }
    }

    private final Label empty = Ui.secondary("");

    public BarList() {
        super(7);
        getChildren().add(empty);
    }

    public String getEmptyText() {
        return empty.getText();
    }

    /** Tekst pokazywany, gdy nie ma żadnych danych. */
    public void setEmptyText(String text) {
        empty.setText(text);
    }

    void setBars(List<Bar> bars) {
        if (bars.isEmpty()) {
            getChildren().setAll(empty);
            return;
        }
        getChildren().remove(empty);
        while (getChildren().size() > bars.size()) {
            getChildren().remove(getChildren().size() - 1);
        }
        while (getChildren().size() < bars.size()) {
            getChildren().add(new Row());
        }
        double max = bars.stream().mapToDouble(Bar::value).max().orElse(0);
        for (int i = 0; i < bars.size(); i++) {
            ((Row) getChildren().get(i)).set(bars.get(i), max);
        }
    }
}
