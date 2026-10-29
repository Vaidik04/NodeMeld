package org.swarmos.domain.failure

import kotlinx.coroutines.delay
import org.swarmos.protocol.ErrorCodes

data class FailureInjectionConfig(
    val enableInjection: Boolean = false,
    val artificialDelayMs: Long = 0L,
    val packetDropRate: Double = 0.0, // 0.0 to 1.0
    val injectCorruptHash: Boolean = false,
    val simulateWorkerCrashRate: Double = 0.0
)

/**
 * Controlled Failure Injection Engine for fault tolerance research and testing.
 */
object FailureInjector {

    @Volatile
    var config: FailureInjectionConfig = FailureInjectionConfig()

    /**
     * Applies artificial latency delay if configured.
     */
    suspend fun maybeApplyDelay() {
        if (!config.enableInjection || config.artificialDelayMs <= 0) return
        delay(config.artificialDelayMs)
    }

    /**
     * Returns true if packet should be dropped to simulate radio blackout.
     */
    fun shouldDropPacket(): Boolean {
        if (!config.enableInjection || config.packetDropRate <= 0.0) return false
        return Math.random() < config.packetDropRate
    }

    /**
     * Simulates payload corruption by modifying hash.
     */
    fun maybeCorruptHash(originalHash: String): String {
        if (!config.enableInjection || !config.injectCorruptHash) return originalHash
        return "corrupted_${originalHash.take(54)}"
    }

    /**
     * Returns a simulated error code if worker crash is triggered.
     */
    fun maybeTriggerSimulatedCrash(): String? {
        if (!config.enableInjection || config.simulateWorkerCrashRate <= 0.0) return null
        return if (Math.random() < config.simulateWorkerCrashRate) ErrorCodes.WORKER_BUSY else null
    }

    fun reset() {
        config = FailureInjectionConfig()
    }
}

