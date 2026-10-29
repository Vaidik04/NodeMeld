package org.swarmos.domain.scheduler

import org.swarmos.domain.model.ConnectionState
import org.swarmos.domain.model.Peer
import org.swarmos.domain.model.Task

enum class SchedulerStrategy {
    ROUND_ROBIN,
    LEAST_IN_FLIGHT,
    COST_AWARE
}

/**
 * Deterministic, explainable Scheduler Policy.
 * Supports Round-Robin, Least In-Flight, and Break-Even Cost-Aware estimation.
 */
class SchedulerPolicy(
    private val estimatedWirelessBandwidthBps: Long = 1_500_000L, // ~1.5 MB/s P2P cluster transfer
    private val estimatedLocalProcessingSpeedMsPerKb: Double = 0.5 // ~500ms per 1MB OCR
) {

    data class SchedulingDecision(
        val selectedPeer: Peer?,           // null means execute locally on coordinator
        val updatedCursor: Int,
        val rationale: String,
        val estimatedLocalCostMs: Long = 0L,
        val estimatedRemoteCostMs: Long = 0L,
        val preferLocal: Boolean = false
    )

    /**
     * Checks if a peer meets all criteria to receive the specified task.
     */
    fun isEligible(peer: Peer, task: Task): Boolean {
        if (peer.connectionState != ConnectionState.CONNECTED) return false
        if (peer.protocolVersion != 1) return false
        if (!peer.supportedTaskTypes.contains(task.taskType)) return false
        if (peer.inFlightCount >= peer.maxInFlightTasks) return false
        if (!peer.isAvailable || peer.isPaused) return false
        if (task.inputSizeBytes > peer.maxInputBytes) return false
        return true
    }

    /**
     * Estimates wireless transfer duration in milliseconds.
     */
    fun estimateTransferMs(sizeBytes: Long): Long {
        if (sizeBytes <= 0) return 20L
        return ((sizeBytes.toDouble() / estimatedWirelessBandwidthBps.toDouble()) * 1000.0).toLong().coerceAtLeast(30L)
    }

    /**
     * Estimates local processing time on coordinator without wireless overhead.
     */
    fun estimateLocalProcessingMs(sizeBytes: Long): Long {
        val sizeKb = sizeBytes / 1024.0
        return (sizeKb * estimatedLocalProcessingSpeedMsPerKb).toLong().coerceIn(100L, 8000L)
    }

    /**
     * Computes break-even cost estimate:
     * T_remote = T_queue + T_transfer_in + T_worker_exec + T_transfer_out
     */
    fun estimateRemoteCostMs(peer: Peer, task: Task): Long {
        val transferIn = estimateTransferMs(task.inputSizeBytes)
        val transferOut = 50L // typical text payload transfer
        val queueWait = peer.inFlightCount * 400L // estimated wait per in-flight task
        val workerExec = estimateLocalProcessingMs(task.inputSizeBytes) // base computation estimate
        return transferIn + transferOut + queueWait + workerExec
    }

    /**
     * Selects worker using default or specified strategy.
     */
    fun selectWorker(
        candidates: List<Peer>,
        task: Task,
        currentRotationCursor: Int,
        strategy: SchedulerStrategy = SchedulerStrategy.LEAST_IN_FLIGHT,
        coordinatorCanExecute: Boolean = true
    ): SchedulingDecision? {
        val eligiblePeers = candidates.filter { isEligible(it, task) }

        if (eligiblePeers.isEmpty()) {
            return if (coordinatorCanExecute) {
                SchedulingDecision(
                    selectedPeer = null,
                    updatedCursor = currentRotationCursor,
                    rationale = "No remote peers eligible; local coordinator execution selected",
                    preferLocal = true
                )
            } else null
        }

        return when (strategy) {
            SchedulerStrategy.ROUND_ROBIN -> {
                val selectedIndex = Math.floorMod(currentRotationCursor, eligiblePeers.size)
                val selectedPeer = eligiblePeers[selectedIndex]
                SchedulingDecision(
                    selectedPeer = selectedPeer,
                    updatedCursor = currentRotationCursor + 1,
                    rationale = "Round-robin selected worker ${selectedPeer.alias} (index $selectedIndex)"
                )
            }

            SchedulerStrategy.LEAST_IN_FLIGHT -> {
                val minInFlight = eligiblePeers.minOf { it.inFlightCount }
                val tiedPeers = eligiblePeers.filter { it.inFlightCount == minInFlight }
                val selectedIndex = Math.floorMod(currentRotationCursor, tiedPeers.size)
                val selectedPeer = tiedPeers[selectedIndex]
                val rationale = if (tiedPeers.size > 1) {
                    "least in-flight ($minInFlight), tie-break selected index $selectedIndex (${selectedPeer.alias})"
                } else {
                    "least in-flight ($minInFlight) on worker ${selectedPeer.alias}"
                }
                SchedulingDecision(
                    selectedPeer = selectedPeer,
                    updatedCursor = currentRotationCursor + 1,
                    rationale = rationale
                )
            }

            SchedulerStrategy.COST_AWARE -> {
                val localCost = estimateLocalProcessingMs(task.inputSizeBytes)

                val candidateCosts = eligiblePeers.map { peer ->
                    peer to estimateRemoteCostMs(peer, task)
                }
                val bestCandidate = candidateCosts.minByOrNull { it.second }

                if (bestCandidate != null) {
                    val (peer, remoteCost) = bestCandidate
                    if (coordinatorCanExecute && remoteCost > localCost * 1.5) {
                        SchedulingDecision(
                            selectedPeer = null,
                            updatedCursor = currentRotationCursor,
                            rationale = "Cost-aware break-even: remote (${remoteCost}ms) > local (${localCost}ms); local execution chosen to avoid wireless transfer overhead",
                            estimatedLocalCostMs = localCost,
                            estimatedRemoteCostMs = remoteCost,
                            preferLocal = true
                        )
                    } else {
                        SchedulingDecision(
                            selectedPeer = peer,
                            updatedCursor = currentRotationCursor + 1,
                            rationale = "Cost-aware selected ${peer.alias} (estimated: ${remoteCost}ms remote vs ${localCost}ms local)",
                            estimatedLocalCostMs = localCost,
                            estimatedRemoteCostMs = remoteCost,
                            preferLocal = false
                        )
                    }
                } else null
            }
        }
    }
}
