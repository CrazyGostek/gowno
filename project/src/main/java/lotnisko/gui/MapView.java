package lotnisko.gui;

import lotnisko.model.*;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

/** Rysuje płytę lotniska: pas, drogi i stanowiska. */
class MapView extends Pane {
    private static final Color GROUND = Color.web("#16211d");
    private static final Color CONCRETE = Color.web("#29313a");
    private static final Color ASPHALT = Color.web("#363f49");
    private static final Color ROAD = Color.web("#4d5864");
    private static final Color MARKING = Color.web("#c9d1d9");
    private static final Color TAXI_LINE = Color.web("#a98a2c");
    private static final Color TEXT = Color.web("#e8edf2");
    private static final Color TEXT_DIM = Color.web("#a3afbb");
    private static final Color CRITICAL = Color.web("#dc3c3d");

    private final AirportMap map;
    private final Canvas canvas = new Canvas();

    private double scale = 1;
    private double offsetX;
    private double offsetY;
    private Point mouse;

    MapView(AirportMap map) {
        this.map = map;
        getChildren().add(canvas);
        setMinSize(300, 200);
        canvas.setOnMouseMoved(e -> showInfoAt(toMap(e.getX(), e.getY())));
        canvas.setOnMouseExited(e -> showInfoAt(null));
    }

    @Override
    protected void layoutChildren() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
        draw();
    }

    private void showInfoAt(Point point) {
        mouse = point;
        draw();
    }

    private Point toMap(double x, double y) {
        return new Point((x - offsetX) / scale, (y - offsetY) / scale);
    }

    /** Element pod kursorem; drogi mają pierwszeństwo przed stanowiskami. */
    private Restrictable findItem(Point point) {
        for (Road road : map.getRoads()) {
            if (distanceToRoad(road, point) < 9) {
                return road;
            }
        }
        for (Stand stand : map.getStands()) {
            Point center = stand.getPosition();
            if (Math.abs(point.x() - center.x()) < 70 && point.y() > 260 && point.y() < 408) {
                return stand;
            }
        }
        return null;
    }

    private static double distanceToRoad(Road road, Point p) {
        Point a = road.getFrom().getPosition();
        Point b = road.getTo().getPosition();
        double dx = b.x() - a.x();
        double dy = b.y() - a.y();
        double t = ((p.x() - a.x()) * dx + (p.y() - a.y()) * dy) / (dx * dx + dy * dy);
        t = Math.max(0, Math.min(1, t));
        return p.distanceTo(new Point(a.x() + t * dx, a.y() + t * dy));
    }

    // --- rysowanie ---

    void draw() {
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.setTransform(1, 0, 0, 1, 0, 0);
        g.setFill(GROUND);
        g.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
        scale = Math.min(canvas.getWidth() / AirportMap.WIDTH, canvas.getHeight() / AirportMap.HEIGHT);
        offsetX = (canvas.getWidth() - AirportMap.WIDTH * scale) / 2;
        offsetY = (canvas.getHeight() - AirportMap.HEIGHT * scale) / 2;
        g.translate(offsetX, offsetY);
        g.scale(scale, scale);
        g.setTextBaseline(VPos.CENTER);

        drawRunwayAndTaxiways(g);
        drawBuildings(g);
        drawStands(g);
        drawRoads(g);
        drawHoverInfo(g);
    }

    private void drawRunwayAndTaxiways(GraphicsContext g) {
        double w = AirportMap.WIDTH;
        g.setFill(CONCRETE);
        g.fillRect(40, 222, w - 80, 250);

        g.setStroke(ASPHALT);
        g.setLineWidth(30);
        g.strokeLine(AirportMap.ENTRY_X, AirportMap.TAXIWAY_IN_Y, AirportMap.EXIT_X, AirportMap.TAXIWAY_IN_Y);
        g.strokeLine(AirportMap.ENTRY_X, AirportMap.TAXIWAY_OUT_Y, AirportMap.EXIT_X, AirportMap.TAXIWAY_OUT_Y);
        g.strokeLine(AirportMap.ENTRY_X, AirportMap.RUNWAY_Y, AirportMap.ENTRY_X, AirportMap.TAXIWAY_OUT_Y);
        g.strokeLine(AirportMap.EXIT_X, AirportMap.RUNWAY_Y, AirportMap.EXIT_X, AirportMap.TAXIWAY_OUT_Y);
        for (Stand stand : map.getStands()) {
            double x = stand.getPosition().x();
            g.strokeLine(x, AirportMap.TAXIWAY_IN_Y, x, 262);
        }

        g.setStroke(TAXI_LINE);
        g.setLineWidth(1.5);
        g.strokeLine(AirportMap.ENTRY_X, AirportMap.TAXIWAY_IN_Y, AirportMap.EXIT_X, AirportMap.TAXIWAY_IN_Y);
        g.strokeLine(AirportMap.ENTRY_X, AirportMap.TAXIWAY_OUT_Y, AirportMap.EXIT_X, AirportMap.TAXIWAY_OUT_Y);
        g.strokeLine(AirportMap.ENTRY_X, AirportMap.RUNWAY_Y, AirportMap.ENTRY_X, AirportMap.TAXIWAY_OUT_Y);
        g.strokeLine(AirportMap.EXIT_X, AirportMap.RUNWAY_Y, AirportMap.EXIT_X, AirportMap.TAXIWAY_OUT_Y);
        for (Stand stand : map.getStands()) {
            double x = stand.getPosition().x();
            g.strokeLine(x, AirportMap.TAXIWAY_IN_Y, x, 365);
        }

        g.setFill(Color.web("#20262d"));
        g.fillRect(0, AirportMap.RUNWAY_Y - 24, w, 48);
        g.setStroke(MARKING);
        g.setLineWidth(2);
        g.setLineDashes(28, 22);
        g.strokeLine(130, AirportMap.RUNWAY_Y, w - 90, AirportMap.RUNWAY_Y);
        g.setLineDashes();
        g.setFill(MARKING);
        for (int i = 0; i < 6; i++) {
            g.fillRect(20, AirportMap.RUNWAY_Y - 19 + i * 7, 34, 3);
        }
        text(g, "09", 72, AirportMap.RUNWAY_Y, 16, MARKING, TextAlignment.LEFT, true);
    }

    private void drawBuildings(GraphicsContext g) {
        building(g, 40, 562, 200, 86, "Baza pojazdów", 200, 636);
        building(g, 1010, 562, 150, 86, "Baza paliw", 1085, 636);
        g.setFill(ASPHALT);
        g.fillRoundRect(505, 512, 190, 40, 8, 8);
        g.setFill(Color.web("#3a4653"));
        g.fillRoundRect(270, 556, 660, 92, 14, 14);
        text(g, "TERMINAL", 600, 596, 20, TEXT, TextAlignment.CENTER, true);
        text(g, "Sortownia bagażu i catering", 600, 620, 12, TEXT_DIM, TextAlignment.CENTER, false);
    }

    private void building(GraphicsContext g, double x, double y, double w, double h, String name,
                          double textX, double textY) {
        g.setFill(ASPHALT);
        g.fillRoundRect(x, y, w, h, 10, 10);
        TextAlignment align = textX > x + w * 0.7 ? TextAlignment.RIGHT : TextAlignment.CENTER;
        text(g, name, textX + (align == TextAlignment.RIGHT ? 30 : 0), textY, 12, TEXT_DIM, align, false);
    }

    private void drawStands(GraphicsContext g) {
        for (Stand stand : map.getStands()) {
            double x = stand.getPosition().x();
            boolean blocked = stand.isRestricted() || map.getApron().isRestricted();
            if (blocked) {
                g.setFill(CRITICAL.deriveColor(0, 1, 1, 0.22));
                g.fillRoundRect(x - 70, 262, 140, 146, 10, 10);
            }
            g.setStroke(blocked ? CRITICAL : Color.web("#5d6975"));
            g.setLineWidth(blocked ? 2 : 1);
            g.strokeRoundRect(x - 70, 262, 140, 146, 10, 10);
            text(g, stand.getCode(), x - 60, 276, 14, TEXT, TextAlignment.LEFT, true);
            if (blocked) {
                text(g, "✕ STOP", x + 62, 276, 11, TEXT, TextAlignment.RIGHT, true);
            }
        }
    }

    private void drawRoads(GraphicsContext g) {
        g.setStroke(ROAD);
        g.setLineWidth(15);
        for (Road road : map.getRoads()) {
            line(g, road);
        }
        g.setStroke(MARKING.deriveColor(0, 1, 1, 0.35));
        g.setLineWidth(1);
        g.setLineDashes(6, 6);
        for (Road road : map.getRoads()) {
            line(g, road);
        }
        g.setLineDashes();
        for (Road road : map.getRoads()) {
            Point a = road.getFrom().getPosition();
            Point b = road.getTo().getPosition();
            double x = (a.x() + b.x()) / 2;
            double y = (a.y() + b.y()) / 2;
            if (road.isRestricted()) {
                g.setStroke(CRITICAL);
                g.setLineWidth(7);
                line(g, road);
                g.setFill(CRITICAL);
                g.fillOval(x - 10, y - 10, 20, 20);
                g.setStroke(Color.WHITE);
                g.setLineWidth(2.5);
                g.strokeLine(x - 4, y - 4, x + 4, y + 4);
                g.strokeLine(x - 4, y + 4, x + 4, y - 4);
            }
        }
    }

    private void line(GraphicsContext g, Road road) {
        Point a = road.getFrom().getPosition();
        Point b = road.getTo().getPosition();
        g.strokeLine(a.x(), a.y(), b.x(), b.y());
    }

    private void drawHoverInfo(GraphicsContext g) {
        if (mouse == null) {
            return;
        }
        Restrictable item = findItem(mouse);
        if (item == null) {
            return;
        }
        String info = describe(item);
        String[] lines = info.split("\n");
        double width = 0;
        for (String line : lines) {
            width = Math.max(width, textWidth(line, 12));
        }
        width += 20;
        double height = lines.length * 17 + 12;
        double x = Math.min(mouse.x() + 14, AirportMap.WIDTH - width - 4);
        double y = Math.min(mouse.y() + 14, AirportMap.HEIGHT - height - 4);
        g.setFill(Color.web("#0d1217", 0.94));
        g.fillRoundRect(x, y, width, height, 8, 8);
        g.setStroke(Color.web("#5d6975"));
        g.setLineWidth(1);
        g.strokeRoundRect(x, y, width, height, 8, 8);
        for (int i = 0; i < lines.length; i++) {
            text(g, lines[i], x + 10, y + 15 + i * 17, 12, i == 0 ? TEXT : TEXT_DIM, TextAlignment.LEFT, i == 0);
        }
    }

    private String describe(Restrictable place) {
        String text = place.getName();
        if (place.isRestricted()) {
            text += "\nZablokowane: " + place.getReason();
        } else {
            text += "\nOtwarte";
        }
        return text;
    }

    private static double textWidth(String value, double size) {
        Text text = new Text(value);
        text.setFont(Font.font("System", FontWeight.BOLD, size));
        return text.getLayoutBounds().getWidth();
    }

    private static void text(GraphicsContext g, String value, double x, double y, double size, Color color,
                             TextAlignment align, boolean bold) {
        g.setFont(Font.font("System", bold ? FontWeight.BOLD : FontWeight.NORMAL, size));
        g.setTextAlign(align);
        g.setFill(color);
        g.fillText(value, x, y);
    }
}
