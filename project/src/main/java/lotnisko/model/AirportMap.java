package lotnisko.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;

/** Układ lotniska: pas, drogi kołowania, stanowiska i graf dróg serwisowych. */
public class AirportMap {
    public static final double WIDTH = 1200;
    public static final double HEIGHT = 700;

    public static final double RUNWAY_Y = 50;
    public static final double TAXIWAY_IN_Y = 118;
    public static final double TAXIWAY_OUT_Y = 195;
    public static final double ENTRY_X = 100;
    public static final double EXIT_X = 1100;

    private static final double NORTH_ROAD_Y = 236;
    private static final double SOUTH_ROAD_Y = 450;
    private static final double STAND_Y = 320;
    private static final int STAND_COUNT = 6;

    private final List<Node> nodes = new ArrayList<>();
    private final List<Road> roads = new ArrayList<>();
    private final List<Stand> stands = new ArrayList<>();
    /** Droga północna, którą samolot przecina w drodze na stanowisko. */
    private final Map<Stand, Road> crossings = new HashMap<>();
    private final Apron apron = new Apron();

    private final Node depot;
    private final Node fuelBase;
    private final Node sortingBay;

    public AirportMap() {
        Node[] north = new Node[STAND_COUNT + 1];
        Node[] south = new Node[STAND_COUNT + 1];
        for (int i = 0; i <= STAND_COUNT; i++) {
            double x = 120 + 160 * i;
            north[i] = addNode("Pn" + (i + 1), x, NORTH_ROAD_Y);
            south[i] = addNode("Pd" + (i + 1), x, SOUTH_ROAD_Y);
            addRoad("Łącznik " + (i + 1), north[i], south[i]);
            if (i > 0) {
                addRoad("Droga północna " + i, north[i - 1], north[i]);
            }
        }
        for (int i = 0; i < STAND_COUNT; i++) {
            String code = "S" + (i + 1);
            double x = 200 + 160 * i;
            Node junction = addNode("Zjazd " + code, x, SOUTH_ROAD_Y);
            Node access = addNode("Wjazd " + code, x, 412);
            addRoad("Droga południowa " + (2 * i + 1), south[i], junction);
            addRoad("Droga południowa " + (2 * i + 2), junction, south[i + 1]);
            addRoad("Dojazd " + code, junction, access);
            Stand stand = new Stand(code, new Point(x, STAND_Y), access);
            stands.add(stand);
            crossings.put(stand, getRoad(north[i], north[i + 1]));
        }
        depot = addNode("Baza pojazdów", 120, 555);
        sortingBay = addNode("Sortownia i catering", 600, 508);
        fuelBase = addNode("Baza paliw", 1080, 555);
        addRoad("Wyjazd z bazy pojazdów", depot, south[0]);
        addRoad("Wyjazd z sortowni", sortingBay, south[3]);
        addRoad("Wyjazd z bazy paliw", fuelBase, south[STAND_COUNT]);
    }

    private Node addNode(String name, double x, double y) {
        Node node = new Node(name, x, y);
        nodes.add(node);
        return node;
    }

    private void addRoad(String name, Node from, Node to) {
        roads.add(new Road(name, from, to));
    }

    /**
     * Sprawdzenie przejezdności dróg: najkrótsza trasa (algorytm Dijkstry)
     * omijająca odcinki zablokowane i z zagrożeniem. Pusty wynik oznacza brak przejazdu.
     */
    public Optional<Route> findRoute(Node start, Node target) {
        record Step(Node node, double cost) {
        }
        Map<Node, Double> costs = new HashMap<>();
        Map<Node, Node> previous = new HashMap<>();
        Set<Node> visited = new HashSet<>();
        PriorityQueue<Step> open = new PriorityQueue<>((a, b) -> Double.compare(a.cost(), b.cost()));
        costs.put(start, 0.0);
        open.add(new Step(start, 0));

        while (!open.isEmpty()) {
            Node node = open.poll().node();
            if (node == target) {
                return Optional.of(buildRoute(previous, start, target));
            }
            if (!visited.add(node)) {
                continue;
            }
            for (Road road : roads) {
                if (!road.touches(node) || !road.isOpen()) {
                    continue;
                }
                Node next = road.getOtherEnd(node);
                double cost = costs.get(node) + road.getLength();
                if (cost < costs.getOrDefault(next, Double.MAX_VALUE)) {
                    costs.put(next, cost);
                    previous.put(next, node);
                    open.add(new Step(next, cost));
                }
            }
        }
        return Optional.empty();
    }

    private Route buildRoute(Map<Node, Node> previous, Node start, Node target) {
        LinkedList<Node> path = new LinkedList<>();
        double length = 0;
        Node node = target;
        path.addFirst(node);
        while (node != start) {
            Node before = previous.get(node);
            length += before.getPosition().distanceTo(node.getPosition());
            node = before;
            path.addFirst(node);
        }
        return new Route(List.copyOf(path), length);
    }

    /** Czy wszystkie odcinki między kolejnymi węzłami są otwarte. */
    public boolean isPassable(List<Node> path) {
        for (int i = 1; i < path.size(); i++) {
            Road road = getRoad(path.get(i - 1), path.get(i));
            if (road == null || !road.isOpen()) {
                return false;
            }
        }
        return true;
    }

    /** Czy samolot może przeciąć drogę północną przed tym stanowiskiem. */
    public boolean isCrossingOpen(Stand stand) {
        return crossings.get(stand).isOpen();
    }

    /** Czy samolot jest jeszcze między drogą kołowania a drogą północną. */
    public static boolean isBeforeCrossing(Point position) {
        return position.y() < NORTH_ROAD_Y;
    }

    /**
     * Zamknięta droga, na której stoi pojazd, jeśli do jej środka jeszcze nie dojechał
     * (znak zagrożenia jest na środku). W innych przypadkach null.
     */
    public Road getClosedRoadAhead(Vehicle vehicle) {
        Node next = vehicle.getAnchor();
        for (Road road : roads) {
            if (!road.isOpen() && road.touches(next) && road.contains(vehicle.getPosition())
                    && vehicle.getPosition().distanceTo(next.getPosition()) > road.getLength() / 2) {
                return road;
            }
        }
        return null;
    }

    public Road getRoad(Node a, Node b) {
        for (Road road : roads) {
            if (road.connects(a, b)) {
                return road;
            }
        }
        return null;
    }

    public List<Road> getRoads() {
        return Collections.unmodifiableList(roads);
    }

    public List<Stand> getStands() {
        return Collections.unmodifiableList(stands);
    }

    public Apron getApron() {
        return apron;
    }

    public Node getDepot() {
        return depot;
    }

    public Node getFuelBase() {
        return fuelBase;
    }

    public Node getSortingBay() {
        return sortingBay;
    }
}
