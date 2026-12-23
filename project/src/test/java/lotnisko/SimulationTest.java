package lotnisko;

import lotnisko.model.*;
import lotnisko.simulation.DispatchException;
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

    /** Doba z losowymi przylotami: nic nie może się zakleszczyć. */
    @Test
    public void longRandomRunKeepsMoving() {
        for (int seed = 0; seed < 5; seed++) {
            Random random = new Random(seed);
            Simulation long_ = new Simulation(random);
            long_.populate();
            for (int minute = 0; minute < 24 * 60; minute++) {
                long_.step(1);
            }
            int before = long_.getStatistics().getFlights().size();
            long_.step(180);
            int after = long_.getStatistics().getFlights().size();
            System.out.printf("ziarno %d: odloty %d, punktualność %.0f%%, śr. opóźnienie %.1f min%n",
                    seed, after, long_.getStatistics().getPunctuality(),
                    long_.getStatistics().getAverageDelay());
            assertTrue("Symulacja stanęła", after > before + 5);
        }
    }
}
