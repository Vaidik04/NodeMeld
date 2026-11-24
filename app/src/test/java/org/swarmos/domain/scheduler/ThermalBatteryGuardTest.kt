package org.swarmos.domain.scheduler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThermalBatteryGuardTest {

    private val guard = ThermalBatteryGuard()

    @Test
    fun `optimal state allows full configured concurrency`() {
        val snapshot = guard.evaluateHealth(
            maxConfiguredInFlight = 4,
            batteryPct = 85,
            isCharging = false,
            thermalState = ThermalState.NORMAL
        )

        assertEquals(4, snapshot.allowedMaxInFlight)
        assertFalse(snapshot.isThrottled)
        assertFalse(snapshot.shouldPause)
    }

    @Test
    fun `critical thermal state pauses worker execution`() {
        val snapshot = guard.evaluateHealth(
            maxConfiguredInFlight = 4,
            batteryPct = 90,
            isCharging = true,
            thermalState = ThermalState.CRITICAL
        )

        assertEquals(0, snapshot.allowedMaxInFlight)
        assertTrue(snapshot.isThrottled)
        assertTrue(snapshot.shouldPause)
    }

    @Test
    fun `critical battery pauses worker execution when discharging`() {
        val snapshot = guard.evaluateHealth(
            maxConfiguredInFlight = 4,
            batteryPct = 8,
            isCharging = false,
            thermalState = ThermalState.NORMAL
        )

        assertEquals(0, snapshot.allowedMaxInFlight)
        assertTrue(snapshot.isThrottled)
        assertTrue(snapshot.shouldPause)
    }

    @Test
    fun `severe thermal state throttles concurrency to 1 task`() {
        val snapshot = guard.evaluateHealth(
            maxConfiguredInFlight = 4,
            batteryPct = 70,
            isCharging = false,
            thermalState = ThermalState.SEVERE
        )

        assertEquals(1, snapshot.allowedMaxInFlight)
        assertTrue(snapshot.isThrottled)
        assertFalse(snapshot.shouldPause)
    }

    @Test
    fun `low battery throttles concurrency to 1 task when discharging`() {
        val snapshot = guard.evaluateHealth(
            maxConfiguredInFlight = 4,
            batteryPct = 18,
            isCharging = false,
            thermalState = ThermalState.NORMAL
        )

        assertEquals(1, snapshot.allowedMaxInFlight)
        assertTrue(snapshot.isThrottled)
        assertFalse(snapshot.shouldPause)
    }

    @Test
    fun `charging battery bypasses low battery throttle`() {
        val snapshot = guard.evaluateHealth(
            maxConfiguredInFlight = 4,
            batteryPct = 18,
            isCharging = true,
            thermalState = ThermalState.NORMAL
        )

        assertEquals(4, snapshot.allowedMaxInFlight)
        assertFalse(snapshot.isThrottled)
        assertFalse(snapshot.shouldPause)
    }

    @Test
    fun `moderate thermal state reduces concurrency by half`() {
        val snapshot = guard.evaluateHealth(
            maxConfiguredInFlight = 4,
            batteryPct = 80,
            isCharging = false,
            thermalState = ThermalState.MODERATE
        )

        assertEquals(2, snapshot.allowedMaxInFlight)
        assertTrue(snapshot.isThrottled)
        assertFalse(snapshot.shouldPause)
    }
}
