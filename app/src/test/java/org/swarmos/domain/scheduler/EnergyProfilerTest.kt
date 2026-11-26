package org.swarmos.domain.scheduler

import org.junit.Assert.assertEquals
import org.junit.Test

class EnergyProfilerTest {

    @Test
    fun testPowerAndEnergyCalculations() {
        // 4.0V * 1.5A = 6.0 Watts
        val watts = EnergyProfiler.computePowerWatts(voltageMv = 4000, currentMicroAmps = -1_500_000)
        assertEquals(6.0, watts, 0.001)

        // 6.0 W * 2.5s = 15.0 Joules
        val joules = EnergyProfiler.computeEnergyJoules(powerWatts = watts, durationMs = 2500L)
        assertEquals(15.0, joules, 0.001)

        // EDP = 15.0 J * 2.5 s = 37.5 J*s
        val edp = EnergyProfiler.computeEnergyDelayProduct(energyJoules = joules, durationMs = 2500L)
        assertEquals(37.5, edp, 0.001)
    }

    @Test
    fun testZeroDurationReturnsZeroEnergy() {
        assertEquals(0.0, EnergyProfiler.computeEnergyJoules(5.0, 0L), 0.0001)
        assertEquals(0.0, EnergyProfiler.computeEnergyDelayProduct(5.0, 0L), 0.0001)
    }
}
