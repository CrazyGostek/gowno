package lotnisko;

import lotnisko.model.*;
import lotnisko.simulation.DelayCause;
import lotnisko.simulation.DispatchException;
import lotnisko.simulation.RepairService;
import lotnisko.simulation.Simulation;
import org.junit.Before;
import org.junit.Test;

import java.util.List;
import java.util.Random;

import static org.junit.Assert.*;

public class SimulationTest {
    private Simulation simulation;
    private AirportMap map;

    @Before
    public void setUp() {
        simulation = new Simulation(new Random(7));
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

    /** Doba z losowymi usterkami: nic nie może się zakleszczyć. */
    @Test
    public void longRandomRunKeepsMoving() {
        for (int seed = 0; seed < 5; seed++) {
            Random random = new Random(seed);
            Simulation long_ = new Simulation(random);
            long_.populate();
            for (int minute = 0; minute < 24 * 60; minute++) {
                long_.step(1);
                for (Repairable fault : long_.getRepairService().getFaults()) {
                    try {
                        long_.getRepairService().send(fault);
                    } catch (DispatchException e) {
                        // ekipy zajęte albo brak przejazdu - spróbujemy za minutę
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
}
