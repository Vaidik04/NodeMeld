package org.swarmos.domain.benchmark

/**
 * Pure mathematical benchmark evaluator with defensive numerical guards.
 */
object BenchmarkCalculator {

    /**
     * Calculates speedup ratio: baselineDurationMs / swarmDurationMs.
     * Returns null if either duration is non-positive.
     */
    fun calculateSpeedup(baselineDurationMs: Long, swarmDurationMs: Long): Double? {
        if (baselineDurationMs <= 0 || swarmDurationMs <= 0) {
            return null
        }
        val ratio = baselineDurationMs.toDouble() / swarmDurationMs.toDouble()
        // Round to 2 decimal places
        return Math.round(ratio * 100.0) / 100.0
    }

    /**
     * Calculates throughput in tasks per second.
     * Returns 0.0 if duration is non-positive or task count is zero.
     */
    fun calculateThroughput(successfulTasks: Int, elapsedDurationMs: Long): Double {
        if (successfulTasks <= 0 || elapsedDurationMs <= 0) {
            return 0.0
        }
        val elapsedSeconds = elapsedDurationMs.toDouble() / 1000.0
        val throughput = successfulTasks.toDouble() / elapsedSeconds
        return Math.round(throughput * 100.0) / 100.0
    }
}
