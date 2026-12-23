package lotnisko.gui;

import lotnisko.model.*;
import lotnisko.simulation.Simulation;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Rysuje płytę lotniska: drogi, stanowiska, samoloty i wszystkie pojazdy. */
class MapView extends Pane {
    private static final Color GROUND = Color.web("#16211d");
    private static final Color CONCRETE = Color.web("#29313a");
    private static final Color ASPHALT = Color.web("#363f49");
    private static final Color ROAD = Color.web("#4d5864");
    private static final Color MARKING = Color.web("#c9d1d9");
    private static final Color TAXI_LINE = Color.web("#a98a2c");
    private static final Color TEXT = Color.web("#e8edf2");
    private static final Color TEXT_DIM = Color.web("#a3afbb");
    private static final Color AIRCRAFT = Color.web("#dde3ea");
    private static final Color SELECTION = Color.web("#ffffff");
    private static final Color CRITICAL = Color.web("#dc3c3d");
    private static final Color WARNING = Color.web("#fbb315");
    private static final Color GOOD = Color.web("#0aac23");

    private static final Map<Class<? extends Vehicle>, Color> COLORS = Map.of(
            BaggageCart.class, Color.web("#338ced"),
            FuelTruck.class, Color.web("#e76624"),
            PassengerBus.class, Color.web("#00a888"),
            CateringTruck.class, Color.web("#d28e05"),
            DeicingTruck.class, Color.web("#e24d8b"),
            PushbackTug.class, Color.web("#9887ef"),
            ServiceCar.class, Color.web("#c9d1d9"));

    /** Płynnie wygładzona pozycja na ekranie. */
    private static class Shown {
        private double x;
        private double y;
        private double heading;
    }

    private final Simulation simulation;
    private final AirportMap map;
    private final Canvas canvas = new Canvas();
    private final Map<Object, Shown> shown = new HashMap<>();

    private Set<Class<?>> selectable = Set.of();
    private Consumer<Object> onSelect = item -> {
    };
    private Object selected;
    private Vehicle ownVehicle;
    private List<Node> previewRoute = List.of();
    private boolean showAllRoutes;

    private double scale = 1;
    private double offsetX;
    private double offsetY;
    private Point mouse;
    private double animation;

    MapView(Simulation simulation) {
        this.simulation = simulation;
        this.map = simulation.getMap();
        getChildren().add(canvas);
        setMinSize(300, 200);
        canvas.setOnMouseMoved(e -> mouse = toMap(e.getX(), e.getY()));
        canvas.setOnMouseExited(e -> mouse = null);
        canvas.setOnMouseClicked(e -> {
            Object item = findItem(toMap(e.getX(), e.getY()), true);
            if (item != null) {
                selected = item;
                onSelect.accept(item);
            }
        });
    }

    @Override
    protected void layoutChildren() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
    }

    /** Które elementy mapy można kliknąć w tej roli i co się wtedy dzieje. */
    void setSelection(Set<Class<?>> types, Consumer<Object> action) {
        selectable = types;
        onSelect = action;
    }

    void setSelected(Object item) {
        selected = item;
    }

    void setOwnVehicle(Vehicle vehicle) {
        ownVehicle = vehicle;
    }

    void setPreviewRoute(List<Node> route) {
        previewRoute = route;
    }

    void setShowAllRoutes(boolean show) {
        showAllRoutes = show;
    }

    private Point toMap(double x, double y) {
        return new Point((x - offsetX) / scale, (y - offsetY) / scale);
    }

    /** Element pod kursorem; pojazdy mają pierwszeństwo przed samolotami i drogami. */
    private Object findItem(Point point, boolean onlySelectable) {
        for (Vehicle vehicle : getAllVehicles()) {
            Shown at = shown.get(vehicle);
            if (at != null && Math.hypot(at.x - point.x(), at.y - point.y()) < 14
                    && (!onlySelectable || selectable.contains(Vehicle.class))) {
                return vehicle;
            }
        }
        if (!onlySelectable || selectable.contains(Aircraft.class)) {
            for (Aircraft plane : simulation.getAircraft()) {
                if (plane.getPosition().distanceTo(point) < 42) {
                    return plane;
                }
            }
        }
        if (!onlySelectable || selectable.contains(Road.class)) {
            for (Road road : map.getRoads()) {
                if (distanceToRoad(road, point) < 9) {
                    return road;
                }
            }
        }
        if (!onlySelectable || selectable.contains(Stand.class)) {
            for (Stand stand : map.getStands()) {
                Point center = stand.getPosition();
                if (Math.abs(point.x() - center.x()) < 70 && point.y() > 260 && point.y() < 408) {
                    return stand;
                }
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

    void draw(double seconds) {
        animation += seconds;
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
        drawRoutes(g);
        for (Aircraft plane : simulation.getAircraft()) {
            drawAircraft(g, plane, seconds);
        }
        for (Vehicle vehicle : getAllVehicles()) {
            drawVehicle(g, vehicle, seconds);
        }
        shown.keySet().removeIf(item -> item instanceof Aircraft && !simulation.getAircraft().contains(item));
        drawWeather(g);
        drawLegend(g);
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
            g.setStroke(selected == stand ? SELECTION : blocked ? CRITICAL : Color.web("#5d6975"));
            g.setLineWidth(selected == stand ? 3 : blocked ? 2 : 1);
            g.strokeRoundRect(x - 70, 262, 140, 146, 10, 10);
            text(g, stand.getCode(), x - 60, 276, 14, TEXT, TextAlignment.LEFT, true);
            if (blocked) {
                text(g, "✕ STOP", x + 62, 276, 11, TEXT, TextAlignment.RIGHT, true);
            }
        }
    }

    private void drawRoads(GraphicsContext g) {
        boolean icy = simulation.getEnvironment().getWeather() == Weather.ICE;
        g.setStroke(icy ? Color.web("#6d8496") : ROAD);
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
            if (selected == road) {
                g.setStroke(SELECTION);
                g.setLineWidth(3);
                line(g, road);
            }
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
            if (road.isHazardous()) {
                double top = road.isRestricted() ? y - 34 : y - 12;
                g.setFill(WARNING);
                g.fillPolygon(new double[]{x, x + 13, x - 13}, new double[]{top, top + 22, top + 22}, 3);
                text(g, "!", x, top + 14, 14, Color.BLACK, TextAlignment.CENTER, true);
            }
        }
    }

    private void line(GraphicsContext g, Road road) {
        Point a = road.getFrom().getPosition();
        Point b = road.getTo().getPosition();
        g.strokeLine(a.x(), a.y(), b.x(), b.y());
    }

    /** Pojazdy obsługi i ekipy techniczne. */
    private List<Vehicle> getAllVehicles() {
        List<Vehicle> all = new ArrayList<>(simulation.getVehicles());
        all.addAll(simulation.getRepairService().getCrews());
        return all;
    }

    private void drawRoutes(GraphicsContext g) {
        for (Vehicle vehicle : getAllVehicles()) {
            boolean important = vehicle == selected || vehicle == ownVehicle;
            if (vehicle.getDestination() != null && (important
                    || (showAllRoutes || vehicle instanceof ServiceCar) && vehicle.getStatus() == VehicleStatus.DRIVING)) {
                g.setStroke(colorOf(vehicle).deriveColor(0, 1, 1, important ? 0.95 : 0.4));
                g.setLineWidth(important ? 4 : 2);
                g.beginPath();
                g.moveTo(vehicle.getPosition().x(), vehicle.getPosition().y());
                for (Node node : vehicle.getRoute()) {
                    g.lineTo(node.getPosition().x(), node.getPosition().y());
                }
                g.lineTo(vehicle.getDestination().x(), vehicle.getDestination().y());
                g.stroke();
            }
        }
        if (previewRoute.size() > 1) {
            g.setStroke(SELECTION);
            g.setLineWidth(3);
            g.setLineDashes(8, 6);
            g.beginPath();
            g.moveTo(previewRoute.get(0).getPosition().x(), previewRoute.get(0).getPosition().y());
            for (Node node : previewRoute) {
                g.lineTo(node.getPosition().x(), node.getPosition().y());
            }
            g.stroke();
            g.setLineDashes();
        }
    }

    private Shown smooth(Object item, double x, double y, double heading, double seconds) {
        Shown at = shown.get(item);
        if (at == null || Math.hypot(at.x - x, at.y - y) > 80) {
            at = new Shown();
            at.x = x;
            at.y = y;
            at.heading = heading;
            shown.put(item, at);
            return at;
        }
        double k = Math.min(1, seconds * 12);
        at.x += (x - at.x) * k;
        at.y += (y - at.y) * k;
        double turn = ((heading - at.heading) % 360 + 540) % 360 - 180;
        at.heading += turn * Math.min(1, seconds * 8);
        return at;
    }

    private void drawAircraft(GraphicsContext g, Aircraft plane, double seconds) {
        if (plane.getStatus() == AircraftStatus.WAITING_TO_LAND) {
            return;
        }
        Point p = plane.getPosition();
        Shown at = smooth(plane, p.x(), p.y(), plane.getHeading(), seconds);
        g.save();
        g.translate(at.x, at.y);
        g.rotate(at.heading);
        g.setFill(plane.isRestricted() ? Color.web("#f0a9a9") : AIRCRAFT);
        for (int side = -1; side <= 1; side += 2) {
            g.fillPolygon(new double[]{12, -8, -16, -8}, new double[]{4 * side, 40 * side, 40 * side, 4 * side}, 4);
            g.fillPolygon(new double[]{-33, -44, -49, -43}, new double[]{3 * side, 16 * side, 16 * side, 3 * side}, 4);
        }
        g.fillRoundRect(-45, -6, 90, 12, 24, 12);
        g.setFill(Color.web("#5b6a79"));
        g.fillOval(34, -3, 6, 6);
        if (plane == selected) {
            g.setStroke(SELECTION);
            g.setLineWidth(2);
            g.strokeOval(-54, -54, 108, 108);
        }
        g.restore();

        if (!plane.isAtStand()) {
            label(g, plane.getFlight(), at.x, at.y, 48, 15);
            return;
        }
        double x = plane.getStand().getPosition().x();
        text(g, plane.getFlight(), x - 64, 384, 12, TEXT, TextAlignment.LEFT, true);
        double delay = plane.getExpectedDelay(simulation.getTime());
        String departure = delay >= 1 ? "▲ +" + Math.round(delay) + " min"
                : Simulation.formatTime(plane.getScheduledDeparture());
        text(g, departure, x + 64, 384, 11, delay >= 1 ? WARNING : TEXT_DIM, TextAlignment.RIGHT, true);
        if (plane.getPlan() == null) {
            text(g, "brak planu", x - 64, 399, 11, WARNING, TextAlignment.LEFT, false);
        } else {
            g.setFill(Color.web("#4a5663"));
            g.fillRoundRect(x - 64, 396, 50, 5, 5, 5);
            g.setFill(GOOD);
            g.fillRoundRect(x - 64, 396, 50 * plane.getPlan().getProgress(), 5, 5, 5);
        }
    }

    private void drawVehicle(GraphicsContext g, Vehicle vehicle, double seconds) {
        Point p = vehicle.getPosition();
        double x = p.x();
        double y = p.y();
        if (!vehicle.getRoute().isEmpty()) {
            // ruch prawostronny: pojazdy z naprzeciwka się mijają
            double angle = Math.toRadians(vehicle.getHeading() + 90);
            x += 4 * Math.cos(angle);
            y += 4 * Math.sin(angle);
        }
        Shown at = smooth(vehicle, x, y, vehicle.getHeading(), seconds);
        g.save();
        g.translate(at.x, at.y);
        if (vehicle == ownVehicle || vehicle == selected) {
            g.setStroke(SELECTION);
            g.setLineWidth(vehicle == ownVehicle ? 3 : 2);
            g.strokeOval(-17, -17, 34, 34);
        }
        g.rotate(at.heading);
        g.setFill(GROUND);
        g.fillRoundRect(-12, -7, 24, 14, 6, 6);
        g.setFill(colorOf(vehicle));
        g.fillRoundRect(-11, -6, 22, 12, 5, 5);
        g.setFill(Color.web("#10161c"));
        g.fillRect(5, -4, 3, 8);
        g.restore();

        if (vehicle.isBroken()) {
            g.setFill(CRITICAL);
            g.fillOval(at.x + 5, at.y - 17, 13, 13);
            text(g, "!", at.x + 11.5, at.y - 10.5, 10, Color.WHITE, TextAlignment.CENTER, true);
        }
        ServiceTask task = vehicle.getTask();
        if (vehicle.getStatus() == VehicleStatus.WORKING && task != null) {
            boolean halted = simulation.getHaltCause(task) != null;
            g.setFill(Color.web("#10161c"));
            g.fillRect(at.x - 11, at.y + 13, 22, 4);
            g.setFill(halted ? CRITICAL : GOOD);
            g.fillRect(at.x - 11, at.y + 13, 22 * task.getProgress(), 4);
        }
        label(g, vehicle.getCode(), at.x, at.y, 16, 12);
    }

    /** Podpis na ciemnym tle, żeby był czytelny na każdym kolorze. */
    private void label(GraphicsContext g, String name, double x, double y, double width, double height) {
        g.setFill(Color.web("#10161c", 0.8));
        g.fillRoundRect(x - width / 2, y - height / 2, width, height, 4, 4);
        text(g, name, x, y, 10, Color.WHITE, TextAlignment.CENTER, true);
    }

    static Color colorOf(Vehicle vehicle) {
        return COLORS.get(vehicle.getClass());
    }

    private void drawWeather(GraphicsContext g) {
        Weather weather = simulation.getEnvironment().getWeather();
        if (weather == Weather.CLEAR) {
            return;
        }
        double w = AirportMap.WIDTH;
        double h = AirportMap.HEIGHT;
        if (weather == Weather.ICE) {
            g.setFill(Color.web("#bfe3ff", 0.10));
            g.fillRect(0, 0, w, h);
            g.setFill(Color.web("#e8f5ff", 0.55));
            for (int i = 0; i < 90; i++) {
                double x = (i * 137.5 + 12 * Math.sin(animation + i)) % w;
                double y = (i * 71.3 + animation * (22 + i % 14)) % h;
                g.fillOval(x, y, 3, 3);
            }
            return;
        }
        boolean storm = weather == Weather.STORM;
        g.setFill(Color.web("#0a1020", storm ? 0.24 : 0.12));
        g.fillRect(0, 0, w, h);
        g.setStroke(Color.web("#9dc8f7", 0.35));
        g.setLineWidth(1);
        for (int i = 0; i < (storm ? 220 : 110); i++) {
            double x = (i * 97.3 + animation * 60) % w;
            double y = (i * 53.7 + animation * (420 + i % 90)) % h;
            g.strokeLine(x, y, x + 3, y + 13);
        }
    }

    private void drawLegend(GraphicsContext g) {
        String[] names = {"B - bagaż", "C - cysterna", "A - autobus", "K - catering", "D - odladzarka", "W - wypychacz",
                "T - ekipa techniczna"};
        List<Class<? extends Vehicle>> types = List.of(BaggageCart.class, FuelTruck.class, PassengerBus.class,
                CateringTruck.class, DeicingTruck.class, PushbackTug.class, ServiceCar.class);
        double x = 75;
        for (int i = 0; i < names.length; i++) {
            g.setFill(COLORS.get(types.get(i)));
            g.fillRoundRect(x, 670, 20, 11, 5, 5);
            text(g, names[i], x + 27, 676, 12, TEXT, TextAlignment.LEFT, false);
            x += 155;
        }
    }

    private void drawHoverInfo(GraphicsContext g) {
        if (mouse == null) {
            return;
        }
        Object item = findItem(mouse, false);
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

    private String describe(Object item) {
        if (item instanceof Vehicle vehicle) {
            String text = vehicle + "\n" + vehicle.getStatus();
            if (vehicle.getTask() != null) {
                text += ": " + vehicle.getTask();
            }
            if (vehicle instanceof ServiceCar crew && crew.getJob() != null) {
                text += "\n" + crew.getJob().getFaultName();
            }
            if (vehicle.isBroken()) {
                ServiceCar crew = simulation.getRepairService().getCrew(vehicle);
                text += ": " + vehicle.getFault() + (crew == null ? "\nNikt nie jest wysłany" : "\nZajmuje się tym " + crew.getCode());
            }
            return vehicle.getOperator() == null ? text : text + "\nOperator: " + vehicle.getOperator();
        }
        if (item instanceof Aircraft plane) {
            String text = plane + "  " + plane.getModel() + "\n" + plane.getStatus();
            if (plane.isAtStand()) {
                text += ", odlot " + Simulation.formatTime(plane.getScheduledDeparture());
            }
            return plane.isRestricted() ? text + "\nObsługa wstrzymana: " + plane.getReason() : text;
        }
        Restrictable place = (Restrictable) item;
        String text = place.getName();
        if (place.isRestricted()) {
            text += "\nZablokowane: " + place.getReason();
        } else if (!(item instanceof Road road && road.isHazardous())) {
            text += "\nOtwarte";
        }
        if (item instanceof Road road && road.isHazardous()) {
            text += "\nZgłoszone zagrożenie - przejazd zamknięty";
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
