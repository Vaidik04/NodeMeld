package org.swarmos.domain.scheduler

import org.swarmos.domain.model.ConnectionState
import org.swarmos.domain.model.Peer
import org.swarmos.domain.model.Task

/**
 * Deterministic, explainable Scheduler Policy.
 * No AI or heuristics; deterministic selection based on capability, in-flight load, and round-robin tie-breaking.
 */
class SchedulerPolicy {

    data class SchedulingDecision(
        val selectedPeer: Peer,
        val updatedCursor: Int,
        val rationale: String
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
     * Selects the optimal peer from candidate peers for the given task.
     * Strategy:
     * 1. Filter to eligible peers.
     * 2. Find minimum in-flight task count among eligible peers.
     * 3. Among peers tied for minimum in-flight count, use round-robin cursor to break tie.
     */
    fun selectWorker(
        candidates: List<Peer>,
        task: Task,
        currentRotationCursor: Int
    ): SchedulingDecision? {
        val eligiblePeers = candidates.filter { isEligible(it, task) }
        if (eligiblePeers.isEmpty()) return null

        val minInFlight = eligiblePeers.minOf { it.inFlightCount }
        val tiedPeers = eligiblePeers.filter { it.inFlightCount == minInFlight }

        val selectedIndex = if (tiedPeers.size == 1) {
            0
        } else {
            Math.floorMod(currentRotationCursor, tiedPeers.size)
        }

        val selectedPeer = tiedPeers[selectedIndex]
        val nextCursor = currentRotationCursor + 1

        val rationale = if (tiedPeers.size > 1) {
            "least in-flight ($minInFlight), tie-break selected index $selectedIndex (${selectedPeer.alias})"
        } else {
            "least in-flight ($minInFlight) on worker ${selectedPeer.alias}"
        }

        return SchedulingDecision(
            selectedPeer = selectedPeer,
            updatedCursor = nextCursor,
            rationale = rationale
        )
    }
}
