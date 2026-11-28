package org.swarmos.domain.scheduler

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager

/**
 * Live Android OS hardware telemetry reader & Energy-Delay Product (EDP) profiler.
 * Reads PowerManager thermal status (API 29+) and BatteryManager capacity, charging,
 * temperature, voltage, and instantaneous microampere current draw.
 */
class HardwareTelemetryCollector(
    private val context: Context,
    private val thermalBatteryGuard: ThermalBatteryGuard = ThermalBatteryGuard()
) {

    fun readBatterySnapshot(): RawBatteryMetrics {
        return try {
            val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else 100

            val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

            val tempTenthsC = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 250) ?: 250
            val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 3800) ?: 3800

            val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val currentMicroAmps = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0

            RawBatteryMetrics(
                batteryPct = batteryPct.coerceIn(0, 100),
                isCharging = isCharging,
                temperatureCelsius = tempTenthsC / 10.0,
                voltageMv = voltageMv,
                currentMicroAmps = currentMicroAmps
            )
        } catch (_: Exception) {
            RawBatteryMetrics(100, false, 25.0, 3800, 0)
        }
    }

    fun readThermalState(): ThermalState {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                return when (powerManager?.currentThermalStatus) {
                    PowerManager.THERMAL_STATUS_NONE -> ThermalState.NORMAL
                    PowerManager.THERMAL_STATUS_LIGHT -> ThermalState.LIGHT
                    PowerManager.THERMAL_STATUS_MODERATE -> ThermalState.MODERATE
                    PowerManager.THERMAL_STATUS_SEVERE -> ThermalState.SEVERE
                    PowerManager.THERMAL_STATUS_CRITICAL,
                    PowerManager.THERMAL_STATUS_EMERGENCY,
                    PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalState.CRITICAL
                    else -> ThermalState.NORMAL
                }
            }
            val battery = readBatterySnapshot()
            when {
                battery.temperatureCelsius >= 46.0 -> ThermalState.CRITICAL
                battery.temperatureCelsius >= 42.0 -> ThermalState.SEVERE
                battery.temperatureCelsius >= 38.5 -> ThermalState.MODERATE
                battery.temperatureCelsius >= 35.0 -> ThermalState.LIGHT
                else -> ThermalState.NORMAL
            }
        } catch (_: Exception) {
            ThermalState.NORMAL
        }
    }

    fun evaluateCurrentHealth(maxConfiguredInFlight: Int): DeviceHealthSnapshot {
        val battery = readBatterySnapshot()
        val thermal = readThermalState()
        return thermalBatteryGuard.evaluateHealth(
            maxConfiguredInFlight = maxConfiguredInFlight,
            batteryPct = battery.batteryPct,
            isCharging = battery.isCharging,
            thermalState = thermal
        )
    }
}

data class RawBatteryMetrics(
    val batteryPct: Int,
    val isCharging: Boolean,
    val temperatureCelsius: Double,
    val voltageMv: Int,
    val currentMicroAmps: Int
)

/**
 * Pure Energy-Delay Product (EDP) and Joule energy consumption calculator for research benchmarks.
 */
object EnergyProfiler {

    /**
     * Computes instantaneous power in Watts: P = V * I.
     */
    fun computePowerWatts(voltageMv: Int, currentMicroAmps: Int): Double {
        val volts = voltageMv / 1000.0
        val amps = kotlin.math.abs(currentMicroAmps) / 1_000_000.0
        return volts * amps
    }

    /**
     * Computes energy consumed in Joules over [durationMs] given average [powerWatts].
     */
    fun computeEnergyJoules(powerWatts: Double, durationMs: Long): Double {
        if (durationMs <= 0L || powerWatts <= 0.0) return 0.0
        return powerWatts * (durationMs / 1000.0)
    }

    /**
     * Computes Energy-Delay Product (EDP = Energy_Joules * Duration_Seconds).
     * Lower EDP indicates superior efficiency balancing both speed and battery draw.
     */
    fun computeEnergyDelayProduct(energyJoules: Double, durationMs: Long): Double {
        if (durationMs <= 0L || energyJoules <= 0.0) return 0.0
        return energyJoules * (durationMs / 1000.0)
    }
}
