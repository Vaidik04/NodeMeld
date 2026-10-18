package org.swarmos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.swarmos.domain.benchmark.BenchmarkCalculator

class BenchmarkCalculatorTest {

    @Test
    fun `calculateSpeedup returns valid rounded ratio`() {
        val speedup = BenchmarkCalculator.calculateSpeedup(baselineDurationMs = 10_000L, swarmDurationMs = 5_000L)
        assertEquals(2.0, speedup!!, 0.001)
    }

    @Test
    fun `calculateSpeedup reports honest slowdown when swarm is slower`() {
        // e.g. for small tasks where wireless transfer overhead dominates
        val speedup = BenchmarkCalculator.calculateSpeedup(baselineDurationMs = 1_000L, swarmDurationMs = 2_000L)
        assertEquals(0.5, speedup!!, 0.001)
    }

    @Test
    fun `calculateSpeedup guards against zero and negative durations`() {
        assertNull(BenchmarkCalculator.calculateSpeedup(baselineDurationMs = 0L, swarmDurationMs = 1000L))
        assertNull(BenchmarkCalculator.calculateSpeedup(baselineDurationMs = 1000L, swarmDurationMs = 0L))
        assertNull(BenchmarkCalculator.calculateSpeedup(baselineDurationMs = -500L, swarmDurationMs = 1000L))
    }

    @Test
    fun `calculateThroughput returns tasks per second`() {
        // 10 tasks in 5000 ms (5 seconds) = 2.0 tasks/sec
        val throughput = BenchmarkCalculator.calculateThroughput(successfulTasks = 10, elapsedDurationMs = 5_000L)
        assertEquals(2.0, throughput, 0.001)
    }

    @Test
    fun `calculateThroughput returns zero for zero or negative inputs`() {
        assertEquals(0.0, BenchmarkCalculator.calculateThroughput(successfulTasks = 0, elapsedDurationMs = 5000L), 0.001)
        assertEquals(0.0, BenchmarkCalculator.calculateThroughput(successfulTasks = 10, elapsedDurationMs = 0L), 0.001)
    }
}
