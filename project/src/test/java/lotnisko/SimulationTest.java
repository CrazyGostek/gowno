package lotnisko;

import lotnisko.model.*;
import lotnisko.simulation.DelayCause;
import lotnisko.simulation.DispatchException;
import lotnisko.simulation.RepairService;
import lotnisko.simulation.Simulation;
import org.junit.Before;
import org.junit.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.*;

public class SimulationTest {
    private Simulation simulation;
    private AirportMap map;

    @Before
    public void setUp() {
        simulation = new Simulation(new Random(7));
        simulation.getEnvironment().setAutoWeather(false);
        simulation.getEnvironment().setAutoTraffic(false);
        simulation.getEnvironment().setRandomIncidents(false);
        simulation.populate();
        map = simulation.getMap();
    }

    private Road road(String name) {
        return map.getRoads().stream().filter(r -> r.getName().equals(name)).findFirst().orElseThrow();
    }

    private void runUntil(java.util.function.BooleanSupplier condition, double limit) {
        for (double t = 0; t < limit && !condition.getAsBoolean(); t += 0.1) {
            simulation.step(0.1);
        }
        assertTrue("Warunek nie został spełniony w " + limit + " min", condition.getAsBoolean());
    }

    @Test
    public void planRespectsDependencies() {
        ServicePlan plan = simulation.getAircraft().get(0).getPlan();
        assertTrue(plan.find(TaskType.DEBOARDING).isReady());
        assertTrue(plan.find(TaskType.UNLOADING).isReady());
        assertFalse(plan.find(TaskType.REFUELING).isReady());
        assertFalse(plan.find(TaskType.PUSHBACK).isReady());
        assertEquals(6 + 9 + 8 + 4, plan.getRemainingTime(), 0.001);
    }

    @Test
    public void routeAvoidsBlockedRoad() {
        Node target = map.getStands().get(1).getAccess();
        double direct = map.findRoute(map.getDepot(), target).orElseThrow().length();
        simulation.restrict(road("Droga południowa 1"), "test");
        Route detour = map.findRoute(map.getDepot(), target).orElseThrow();
        assertTrue(detour.length() > direct);
        assertTrue(map.isPassable(detour.nodes()));
    }

    @Test
    public void blockedAccessMeansNoRoute() {
        Stand stand = simulation.getAircraft().get(0).getStand();
        simulation.restrict(road("Dojazd " + stand.getCode()), "test");
        ServiceTask task = simulation.getAircraft().get(0).getPlan().find(TaskType.DEBOARDING);
        Vehicle bus = simulation.getVehicles().stream()
                .filter(v -> v.canPerform(TaskType.DEBOARDING) && v.isAvailable()).findFirst().orElseThrow();
        try {
            simulation.getScheduler().dispatch(task, bus);
            fail();
        } catch (DispatchException e) {
            assertEquals(DelayCause.NO_ROUTE, e.getDelayCause());
        }
    }

    @Test
    public void vehicleOnTheWayTakesDetourAfterBlock() {
        simulation.step(0.05);
        Vehicle bus = simulation.getVehicles().stream()
                .filter(v -> v.getStatus() == VehicleStatus.DRIVING && v.canPerform(TaskType.DEBOARDING)
                        && v.getTask().getAircraft().getStand().getCode().equals("S5"))
                .findFirst().orElseThrow();
        ServiceTask task = bus.getTask();
        simulation.restrict(road("Droga południowa 3"), "test");
        assertSame(task, bus.getTask());
        assertTrue(map.isPassable(bus.getRoute()));
        runUntil(task::isDone, 60);
    }

    @Test
    public void faultReturnsTaskToQueueAndKeepsProgress() {
        ServiceTask task = simulation.getAircraft().get(0).getPlan().find(TaskType.UNLOADING);
        runUntil(() -> task.getProgress() > 0.3, 40);
        simulation.setAutoDispatch(false);
        Vehicle broken = task.getVehicle();
        simulation.reportFault(broken, "test");
        assertTrue(broken.isBroken());
        assertTrue(task.isReady());
        assertTrue(task.getProgress() > 0.3);
        simulation.setAutoDispatch(true);
        runUntil(task::isDone, 60);
        assertEquals(1, simulation.getStatistics().getFaults());
    }

    @Test
    public void nothingIsRepairedWithoutCrew() {
        Vehicle vehicle = simulation.getVehicles().get(0);
        Road road = road("Łącznik 3");
        simulation.reportFault(vehicle, "test");
        simulation.reportIncident(road, "test");
        simulation.restrict(road, "test");
        simulation.step(5 * 60);
        assertTrue(vehicle.isBroken());
        assertTrue(road.isHazardous());
        assertEquals(2, simulation.getRepairService().countUnattended());
    }

    @Test
    public void sentCrewDrivesToVehicleAndRepairsIt() throws DispatchException {
        Vehicle vehicle = simulation.getVehicles().get(0);
        runUntil(() -> vehicle.getStatus() == VehicleStatus.WORKING, 30);
        simulation.reportFault(vehicle, "test");
        ServiceCar crew = simulation.getRepairService().send(vehicle);
        assertEquals(VehicleStatus.DRIVING, crew.getStatus());
        simulation.step(1);
        assertTrue("Ekipa musi najpierw dojechać", vehicle.isBroken());
        runUntil(() -> !vehicle.isBroken(), 20);
        assertTrue(crew.getPosition().distanceTo(vehicle.getPosition()) < 30);
        runUntil(crew::isAtHome, 20);
    }

    /** Ekipa dojeżdża do zagrożenia na każdej drodze, nie wjeżdżając w nie. */
    @Test
    public void crewRemovesHazardFromEveryRoad() throws DispatchException {
        for (int i = 0; i < map.getRoads().size(); i++) {
            setUp();
            simulation.step(4);
            Road road = map.getRoads().get(i);
            simulation.reportIncident(road, "test");
            ServiceCar crew = simulation.getRepairService().send(simulation.getIncidents().get(0));
            Point a = road.getFrom().getPosition();
            Point b = road.getTo().getPosition();
            Point hazard = new Point((a.x() + b.x()) / 2, (a.y() + b.y()) / 2);
            for (double t = 0; road.isHazardous(); t += 0.02) {
                assertTrue("Za długo: " + road, t < 40);
                assertTrue("Wjazd w zagrożenie: " + road, crew.getPosition().distanceTo(hazard) > 3);
                simulation.step(0.02);
            }
            assertTrue(simulation.getIncidents().isEmpty());
        }
    }

    @Test
    public void onlyFreeCrewCanBeSent() throws DispatchException {
        for (int i = 0; i < 3; i++) {
            simulation.reportFault(simulation.getVehicles().get(i), "test");
        }
        RepairService repairs = simulation.getRepairService();
        assertNotSame(repairs.send(simulation.getVehicles().get(0)), repairs.send(simulation.getVehicles().get(1)));
        for (int i : new int[]{0, 2}) {
            try {
                repairs.send(simulation.getVehicles().get(i));
                fail();
            } catch (DispatchException e) {
                assertEquals(DelayCause.NO_VEHICLE, e.getDelayCause());
            }
        }
    }

    @Test
    public void blockedCrewReportsProblemAndCanBeSentAgain() throws DispatchException {
        Vehicle vehicle = simulation.getVehicles().get(0);
        runUntil(() -> vehicle.getStatus() == VehicleStatus.WORKING, 30);
        simulation.reportFault(vehicle, "test");
        RepairService repairs = simulation.getRepairService();
        repairs.send(vehicle);
        Road access = road("Dojazd " + simulation.getAircraft().stream()
                .min(java.util.Comparator.comparing(p -> p.getPosition().distanceTo(vehicle.getPosition())))
                .orElseThrow().getStand().getCode());
        simulation.restrict(access, "test");
        assertNull(repairs.getCrew(vehicle));
        simulation.step(30);
        assertTrue(vehicle.isBroken());
        simulation.release(access);
        repairs.send(vehicle);
        runUntil(() -> !vehicle.isBroken(), 30);
    }

    @Test
    public void suspensionStopsWorkUntilReleased() {
        Aircraft plane = simulation.getAircraft().get(0);
        ServiceTask task = plane.getPlan().find(TaskType.UNLOADING);
        runUntil(() -> task.getProgress() > 0.1, 40);
        simulation.restrict(plane, "test");
        double progress = task.getProgress();
        simulation.step(10);
        assertEquals(progress, task.getProgress(), 0);
        assertTrue(simulation.getStatistics().getLostTime(DelayCause.SAFETY) >= 10);
        simulation.release(plane);
        runUntil(task::isDone, 30);
        assertEquals(10, simulation.getStatistics().getSuspensionTime(), 0.2);
    }

    @Test
    public void stormStopsWorkAndIceAddsDeicing() {
        ServicePlan plan = simulation.getAircraft().get(0).getPlan();
        ServiceTask task = plan.find(TaskType.UNLOADING);
        runUntil(() -> task.getProgress() > 0.1, 40);
        simulation.getEnvironment().setWeather(Weather.STORM);
        double progress = task.getProgress();
        simulation.step(5);
        assertEquals(progress, task.getProgress(), 0);

        simulation.getEnvironment().setWeather(Weather.ICE);
        assertNotNull(plan.find(TaskType.DEICING));
        simulation.getEnvironment().setWeather(Weather.CLEAR);
        assertNull(plan.find(TaskType.DEICING));
    }

    @Test
    public void operatorMustStartTask() {
        Vehicle bus = simulation.getVehicles().stream()
                .filter(v -> v.canPerform(TaskType.DEBOARDING)).findFirst().orElseThrow();
        simulation.takeOver(bus, "Test");
        runUntil(() -> bus.getStatus() == VehicleStatus.WAITING_FOR_OPERATOR, 40);
        ServiceTask task = bus.getTask();
        simulation.step(5);
        assertEquals(0, task.getProgress(), 0);
        simulation.startTask(bus);
        runUntil(task::isDone, 10);
        assertEquals(1, bus.getCompletedTasks());
    }

    @Test
    public void manualPlanAndDispatch() throws DispatchException {
        Simulation manual = new Simulation(new Random(1));
        manual.setAutoPlanning(false);
        manual.setAutoDispatch(false);
        manual.populate();
        Aircraft plane = manual.getAircraft().get(0);
        assertNull(plane.getPlan());
        manual.createPlan(plane, List.of(TaskType.CATERING));
        assertEquals(2, plane.getPlan().getTasks().size());
        ServiceTask task = manual.getScheduler().getQueue().get(0);
        assertEquals(TaskType.CATERING, task.getType());
        Vehicle truck = manual.getVehicles().stream()
                .filter(v -> v.canPerform(TaskType.CATERING)).findFirst().orElseThrow();
        manual.getScheduler().dispatch(task, truck);
        assertEquals(VehicleStatus.DRIVING, truck.getStatus());

        Aircraft waiting = manual.getAircraft().get(1);
        assertNull(waiting.getPlan());
        manual.setAutoPlanning(true);
        assertNotNull(waiting.getPlan());
    }

    @Test
    public void incidentIsClosedAfterCleaningAndControl() throws DispatchException {
        Road road = road("Łącznik 3");
        assertTrue(simulation.reportIncident(road, "test"));
        assertFalse(simulation.reportIncident(road, "test"));
        simulation.restrict(road, "test");
        simulation.getRepairService().send(simulation.getIncidents().get(0));
        simulation.step(30);
        assertFalse(simulation.getIncidents().get(0).needsRepair());
        assertTrue("Przed kontrolą droga jest zamknięta", road.isHazardous());
        simulation.release(road);
        simulation.step(0.1);
        assertTrue(simulation.getIncidents().isEmpty());
        assertFalse(road.isHazardous());
    }

    /** Na każdej drodze po kolei: nic nie przejeżdża przez środek, gdzie leży zagrożenie. */
    @Test
    public void nothingCrossesHazard() {
        for (int i = 0; i < map.getRoads().size(); i++) {
            setUp();
            simulation.step(3 + i % 5);
            Road road = map.getRoads().get(i);
            simulation.reportIncident(road, "test");
            Point a = road.getFrom().getPosition();
            Point b = road.getTo().getPosition();
            Point hazard = new Point((a.x() + b.x()) / 2, (a.y() + b.y()) / 2);
            for (double t = 0; t < 40; t += 0.02) {
                simulation.step(0.02);
                for (Vehicle vehicle : simulation.getVehicles()) {
                    assertTrue(vehicle + " na: " + road, vehicle.getPosition().distanceTo(hazard) > 3);
                }
                for (Aircraft plane : simulation.getAircraft()) {
                    assertTrue(plane + " na: " + road, plane.getPosition().distanceTo(hazard) > 3);
                }
            }
        }
    }

    @Test
    public void vehicleTurnsBackBeforeHazard() {
        Road road = road("Droga południowa 1");
        Point start = road.getFrom().getPosition();
        runUntil(() -> simulation.getVehicles().stream().anyMatch(v -> v.getStatus() == VehicleStatus.DRIVING
                && road.contains(v.getPosition()) && v.getPosition().distanceTo(start) > 1), 10);
        Vehicle vehicle = simulation.getVehicles().stream().filter(v -> v.getStatus() == VehicleStatus.DRIVING
                && road.contains(v.getPosition()) && v.getPosition().distanceTo(start) > 1).findFirst().orElseThrow();
        ServiceTask task = vehicle.getTask();
        assertTrue(vehicle.getPosition().distanceTo(start) < road.getLength() / 2);
        simulation.reportIncident(road, "test");
        assertSame(road.getFrom(), vehicle.getAnchor());
        assertSame(task, vehicle.getTask());
        runUntil(task::isDone, 60);
    }

    @Test
    public void aircraftAvoidsStandBehindHazard() {
        simulation.reportIncident(road("Droga północna 1"), "test");
        simulation.getEnvironment().addArrival();
        runUntil(() -> simulation.countAircraft(AircraftStatus.LANDING) == 1, 5);
        assertNull("S1 jest za zagrożeniem", map.getStands().get(0).getAircraft());
        assertNotNull(map.getStands().get(2).getAircraft());
    }

    @Test
    public void pushbackWaitsUntilHazardIsRemoved() throws DispatchException {
        Aircraft plane = simulation.getAircraft().get(0);
        Road crossing = road("Droga północna 2");
        assertEquals("S2", plane.getStand().getCode());
        simulation.reportIncident(crossing, "test");
        ServiceTask pushback = plane.getPlan().find(TaskType.PUSHBACK);
        runUntil(pushback::isReady, 60);
        assertEquals(DelayCause.NO_ROUTE, simulation.getScheduler().getWaitingCause(pushback));
        simulation.step(60);
        assertEquals(0, pushback.getProgress(), 0);
        simulation.getRepairService().send(simulation.getIncidents().get(0));
        runUntil(pushback::isDone, 30);
    }

    /** Doba z losową pogodą, usterkami i blokadami: nic nie może się zakleszczyć. */
    @Test
    public void longRandomRunKeepsMoving() {
        for (int seed = 0; seed < 5; seed++) {
            Random random = new Random(seed);
            Simulation long_ = new Simulation(random);
            long_.populate();
            Random actions = new Random(seed + 100);
            for (int minute = 0; minute < 24 * 60; minute++) {
                long_.step(1);
                for (Repairable fault : long_.getRepairService().getFaults()) {
                    try {
                        long_.getRepairService().send(fault);
                    } catch (DispatchException e) {
                        // ekipy zajęte albo brak przejazdu - spróbujemy za minutę
                    }
                }
                if (actions.nextInt(25) == 0) {
                    List<Road> roads = long_.getMap().getRoads();
                    long_.restrict(roads.get(actions.nextInt(roads.size())), "losowa");
                }
                if (actions.nextInt(40) == 0) {
                    List<Stand> stands = long_.getMap().getStands();
                    long_.restrict(stands.get(actions.nextInt(stands.size())), "losowa");
                }
                for (Restrictable item : long_.getRestricted()) {
                    if (long_.getTime() - item.getRestrictedSince() > 20) {
                        long_.release(item);
                    }
                }
            }
            int before = long_.getStatistics().getFlights().size();
            long_.step(180);
            int after = long_.getStatistics().getFlights().size();
            System.out.printf("ziarno %d: odloty %d, punktualność %.0f%%, śr. opóźnienie %.1f min, usterki %d%n",
                    seed, after, long_.getStatistics().getPunctuality(),
                    long_.getStatistics().getAverageDelay(), long_.getStatistics().getFaults());
            assertTrue("Symulacja stanęła", after > before + 5);
        }
    }

    @Test
    public void suspendingWholeApronStopsEverything() {
        simulation.restrict(map.getApron(), "test");
        simulation.step(20);
        assertTrue(simulation.getScheduler().getActiveTasks().isEmpty());
        assertEquals(EnumSet.of(TaskStatus.WAITING), EnumSet.copyOf(
                simulation.getAircraft().get(0).getPlan().getTasks().stream().map(ServiceTask::getStatus).toList()));
    }
}
