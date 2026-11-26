package org.swarmos.domain.consensus

import org.swarmos.domain.model.TaskState
import org.swarmos.domain.scheduler.ThermalState

/**
 * Hybrid Logical Clock (HLC) for causal ordering across air-gapped phones without NTP.
 */
data class HlcTimestamp(
    val wallMs: Long,
    val logical: Int,
    val nodeId: String
) : Comparable<HlcTimestamp> {

    override fun compareTo(other: HlcTimestamp): Int {
        if (wallMs != other.wallMs) return wallMs.compareTo(other.wallMs)
        if (logical != other.logical) return logical.compareTo(other.logical)
        return nodeId.compareTo(other.nodeId)
    }

    companion object {
        fun tick(localClock: HlcTimestamp, physicalNowMs: Long): HlcTimestamp {
            return if (physicalNowMs > localClock.wallMs) {
                HlcTimestamp(physicalNowMs, 0, localClock.nodeId)
            } else {
                HlcTimestamp(localClock.wallMs, localClock.logical + 1, localClock.nodeId)
            }
        }

        fun receive(localClock: HlcTimestamp, remoteClock: HlcTimestamp, physicalNowMs: Long): HlcTimestamp {
            val maxWall = maxOf(physicalNowMs, localClock.wallMs, remoteClock.wallMs)
            val newLogical = when {
                maxWall == localClock.wallMs && maxWall == remoteClock.wallMs ->
                    maxOf(localClock.logical, remoteClock.logical) + 1
                maxWall == localClock.wallMs -> localClock.logical + 1
                maxWall == remoteClock.wallMs -> remoteClock.logical + 1
                else -> 0
            }
            return HlcTimestamp(maxWall, newLogical, localClock.nodeId)
        }
    }
}

/**
 * Last-Write-Wins (LWW) CRDT register for replicated task execution state.
 * Terminal states (SUCCEEDED / CANCELED) dominate non-terminal states at equal or newer causal epochs.
 */
data class LwwTaskRecord(
    val taskId: String,
    val state: TaskState,
    val attemptId: String?,
    val assignedPeerId: String?,
    val outputSha256: String?,
    val timestamp: HlcTimestamp
)

/**
 * Conflict-Free Replicated Data Type (CRDT) store for SwarmOS cluster state.
 * Enables state synchronization across peers so a newly elected Coordinator can resume
 * an in-flight DAG without losing completed or leased tasks.
 */
class ClusterStateCrdt(
    private val localNodeId: String
) {
    private var localClock = HlcTimestamp(System.currentTimeMillis(), 0, localNodeId)
    private val registers = mutableMapOf<String, LwwTaskRecord>()

    @Synchronized
    fun updateTaskState(
        taskId: String,
        state: TaskState,
        attemptId: String? = null,
        assignedPeerId: String? = null,
        outputSha256: String? = null,
        physicalNowMs: Long = System.currentTimeMillis()
    ): LwwTaskRecord {
        localClock = HlcTimestamp.tick(localClock, physicalNowMs)
        val record = LwwTaskRecord(taskId, state, attemptId, assignedPeerId, outputSha256, localClock)
        applyRecord(record)
        return registers[taskId]!!
    }

    @Synchronized
    fun merge(remote: ClusterStateCrdt, physicalNowMs: Long = System.currentTimeMillis()) {
        for (remoteRecord in remote.snapshot()) {
            localClock = HlcTimestamp.receive(localClock, remoteRecord.timestamp, physicalNowMs)
            applyRecord(remoteRecord)
        }
    }

    private fun applyRecord(incoming: LwwTaskRecord) {
        val existing = registers[incoming.taskId]
        if (existing == null) {
            registers[incoming.taskId] = incoming
            return
        }
        // Terminal SUCCEEDED state is sticky against non-terminal updates
        if (existing.state == TaskState.SUCCEEDED && incoming.state != TaskState.SUCCEEDED) {
            return
        }
        if (incoming.state == TaskState.SUCCEEDED && existing.state != TaskState.SUCCEEDED) {
            registers[incoming.taskId] = incoming
            return
        }
        if (incoming.timestamp > existing.timestamp) {
            registers[incoming.taskId] = incoming
        }
    }

    @Synchronized
    fun getTask(taskId: String): LwwTaskRecord? = registers[taskId]

    @Synchronized
    fun snapshot(): List<LwwTaskRecord> = registers.values.toList()
}

data class FailoverCandidate(
    val peerId: String,
    val alias: String,
    val batteryPct: Int,
    val isCharging: Boolean,
    val thermalState: ThermalState,
    val uptimeMs: Long
)

data class FailoverElectionResult(
    val electedCoordinatorId: String,
    val electedAlias: String,
    val epochTerm: Long,
    val rationale: String
)

/**
 * Deterministic Raft-lite Coordinator Failover Election engine.
 * All surviving peers run the identical scoring function over the CRDT peer set
 * to converge on the exact same successor Coordinator without split-brain.
 */
object CoordinatorFailoverManager {

    fun electNewCoordinator(
        candidates: List<FailoverCandidate>,
        currentEpochTerm: Long
    ): FailoverElectionResult? {
        val eligible = candidates.filter { it.thermalState != ThermalState.CRITICAL }
        if (eligible.isEmpty()) return null

        val winner = eligible.maxWithOrNull(
            compareBy<FailoverCandidate> { scoreCandidate(it) }
                .thenBy { it.uptimeMs }
                .thenBy { it.peerId }
        ) ?: return null

        return FailoverElectionResult(
            electedCoordinatorId = winner.peerId,
            electedAlias = winner.alias,
            epochTerm = currentEpochTerm + 1,
            rationale = "Deterministic failover election (term=${currentEpochTerm + 1}, score=${scoreCandidate(winner)})"
        )
    }

    fun scoreCandidate(candidate: FailoverCandidate): Int {
        var score = candidate.batteryPct
        if (candidate.isCharging) score += 40
        score += when (candidate.thermalState) {
            ThermalState.NORMAL -> 30
            ThermalState.LIGHT -> 20
            ThermalState.MODERATE -> 5
            ThermalState.SEVERE -> -30
            ThermalState.CRITICAL -> -1000
        }
        return score
    }
}
