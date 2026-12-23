package lotnisko.model;

import java.util.List;

/** Wyznaczona, przejezdna trasa. */
public record Route(List<Node> nodes, double length) {
}
