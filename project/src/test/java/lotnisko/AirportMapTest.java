package lotnisko;

import lotnisko.model.AirportMap;
import lotnisko.model.Road;
import lotnisko.model.Route;
import lotnisko.model.Stand;
import org.junit.Test;

import static org.junit.Assert.*;

public class AirportMapTest {
    private final AirportMap map = new AirportMap();

    private Road road(String name) {
        return map.getRoads().stream().filter(r -> r.getName().equals(name)).findFirst().orElseThrow();
    }

    @Test
    public void everyStandIsReachableFromEveryBase() {
        for (Stand stand : map.getStands()) {
            assertTrue(map.findRoute(map.getDepot(), stand.getAccess()).isPresent());
            assertTrue(map.findRoute(map.getFuelBase(), stand.getAccess()).isPresent());
            assertTrue(map.findRoute(map.getSortingBay(), stand.getAccess()).isPresent());
        }
    }

    @Test
    public void routeAvoidsClosedRoad() {
        Stand stand = map.getStands().get(1);
        double direct = map.findRoute(map.getDepot(), stand.getAccess()).orElseThrow().length();
        road("Droga południowa 1").restrict("test", 0);
        Route detour = map.findRoute(map.getDepot(), stand.getAccess()).orElseThrow();
        assertTrue(detour.length() > direct);
        assertTrue(map.isPassable(detour.nodes()));
    }

    @Test
    public void closedAccessMeansNoRoute() {
        Stand stand = map.getStands().get(0);
        Road access = road("Dojazd " + stand.getCode());
        access.restrict("test", 0);
        assertTrue(map.findRoute(map.getDepot(), stand.getAccess()).isEmpty());
        access.release();
        assertTrue(map.findRoute(map.getDepot(), stand.getAccess()).isPresent());
    }
}
