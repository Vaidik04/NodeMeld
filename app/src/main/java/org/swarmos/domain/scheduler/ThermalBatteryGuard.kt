package org.swarmos.domain.scheduler

/**
 * Thermal throttling states matching Android PowerManager thermal levels.
 */
enum class ThermalState {
    NORMAL,
    LIGHT,
    MODERATE,
    SEVERE,
    CRITICAL
}

/**
 * Complete hardware health snapshot for adaptive scheduling decisions.
 */
data class DeviceHealthSnapshot(
    val batteryPct: Int,
    val isCharging: Boolean,
    val thermalState: ThermalState,
    val allowedMaxInFlight: Int,
    val isThrottled: Boolean,
    val shouldPause: Boolean,
    val statusReason: String
)

/**
 * Dynamic hardware guard that modulates worker task concurrency and triggers protective
 * throttling when battery drops or thermal conditions worsen.
 */
class ThermalBatteryGuard {

    /**
     * Evaluates device health and computes safe in-flight task concurrency.
     */
    fun evaluateHealth(
        maxConfiguredInFlight: Int,
        batteryPct: Int,
        isCharging: Boolean,
        thermalState: ThermalState
    ): DeviceHealthSnapshot {
        // Critical conditions: Pause worker completely to protect hardware
        if (thermalState == ThermalState.CRITICAL) {
            return DeviceHealthSnapshot(
                batteryPct = batteryPct,
                isCharging = isCharging,
                thermalState = thermalState,
                allowedMaxInFlight = 0,
                isThrottled = true,
                shouldPause = true,
                statusReason = "Critical device temperature. Worker execution paused to protect hardware."
            )
        }

        if (batteryPct <= 10 && !isCharging) {
            return DeviceHealthSnapshot(
                batteryPct = batteryPct,
                isCharging = isCharging,
                thermalState = thermalState,
                allowedMaxInFlight = 0,
                isThrottled = true,
                shouldPause = true,
                statusReason = "Battery critically low (${batteryPct}%). Task acceptance halted."
            )
        }

        // Severe conditions: Cap concurrency to 1 task
        if (thermalState == ThermalState.SEVERE) {
            return DeviceHealthSnapshot(
                batteryPct = batteryPct,
                isCharging = isCharging,
                thermalState = thermalState,
                allowedMaxInFlight = 1,
                isThrottled = true,
                shouldPause = false,
                statusReason = "High thermal state detected. Concurrency stepped down to 1 task."
            )
        }

        if (batteryPct <= 20 && !isCharging) {
            return DeviceHealthSnapshot(
                batteryPct = batteryPct,
                isCharging = isCharging,
                thermalState = thermalState,
                allowedMaxInFlight = 1,
                isThrottled = true,
                shouldPause = false,
                statusReason = "Low battery (${batteryPct}%). Throttling concurrency to preserve device."
            )
        }

        // Moderate conditions: Reduce concurrency by 50%
        if (thermalState == ThermalState.MODERATE || (batteryPct <= 35 && !isCharging)) {
            val halfCap = (maxConfiguredInFlight / 2).coerceAtLeast(1)
            return DeviceHealthSnapshot(
                batteryPct = batteryPct,
                isCharging = isCharging,
                thermalState = thermalState,
                allowedMaxInFlight = halfCap,
                isThrottled = halfCap < maxConfiguredInFlight,
                shouldPause = false,
                statusReason = "Moderate thermal or battery load. Concurrency set to $halfCap."
            )
        }

        // Normal operating conditions
        return DeviceHealthSnapshot(
            batteryPct = batteryPct,
            isCharging = isCharging,
            thermalState = thermalState,
            allowedMaxInFlight = maxConfiguredInFlight,
            isThrottled = false,
            shouldPause = false,
            statusReason = "Optimal thermal and battery operating state."
        )
    }
}
