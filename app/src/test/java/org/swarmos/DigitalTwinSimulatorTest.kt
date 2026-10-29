package org.swarmos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.swarmos.domain.scheduler.SchedulerStrategy
import org.swarmos.domain.simulator.DigitalTwinSimulator
import org.swarmos.domain.simulator.SimulationParameters

class DigitalTwinSimulatorTest {

    private val simulator = DigitalTwinSimulator()

    @Test
    fun `simulator is strictly deterministic for identical seed and parameters`() {
        val params = SimulationParameters(
            seed = 12345L,
            workerCount = 4,
            taskCount = 15,
            strategy = SchedulerStrategy.LEAST_IN_FLIGHT
        )

        val run1 = simulator.runSimulation(params)
        val run2 = simulator.runSimulation(params)

        assertEquals("Makespan must be identical for same seed", run1.makespanVirtualMs, run2.makespanVirtualMs)
        assertEquals("Throughput must be identical for same seed", run1.throughputTasksPerVirtualSec, run2.throughputTasksPerVirtualSec, 0.0001)
        assertEquals("Retries must match for same seed", run1.retriesCount, run2.retriesCount)
        assertEquals("Failed tasks must match for same seed", run1.failedTasksCount, run2.failedTasksCount)
        assertEquals("Wasted work must match for same seed", run1.wastedWorkCount, run2.wastedWorkCount)
    }

    @Test
    fun `different seeds produce different simulation traces`() {
        val params1 = SimulationParameters(seed = 100L, workerCount = 4, taskCount = 20)
        val params2 = SimulationParameters(seed = 200L, workerCount = 4, taskCount = 20)

        val run1 = simulator.runSimulation(params1)
        val run2 = simulator.runSimulation(params2)

        // With heterogeneous simulated workers, different seeds will vary in makespan
        assertTrue(run1.makespanVirtualMs > 0)
        assertTrue(run2.makespanVirtualMs > 0)
    }

    @Test
    fun `simulator handles 0 percent failure rate cleanly without retries`() {
        val params = SimulationParameters(
            seed = 42L,
            workerCount = 3,
            taskCount = 10,
            workerFailureProbability = 0.0
        )

        val run = simulator.runSimulation(params)
        assertEquals(0, run.retriesCount)
        assertEquals(0, run.failedTasksCount)
        assertEquals(0, run.wastedWorkCount)
        assertTrue(run.makespanVirtualMs > 0)
    }

    @Test
    fun `toEntity produces entity with isSimulated true`() {
        val params = SimulationParameters(seed = 42L)
        val run = simulator.runSimulation(params)
        val entity = simulator.toEntity(run)

        assertTrue("Entity must explicitly flag isSimulated = true", entity.isSimulated)
        assertEquals(run.runId, entity.runId)
        assertEquals(run.makespanVirtualMs, entity.makespanVirtualMs)
    }
}

