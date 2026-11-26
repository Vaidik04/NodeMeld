package org.swarmos.domain.consensus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.swarmos.domain.model.TaskState
import org.swarmos.domain.scheduler.ThermalState

class ClusterFailoverCrdtTest {

    @Test
    fun testCrdtCommutativeMergeAndTerminalDominance() {
        val nodeA = ClusterStateCrdt("node-A")
        val nodeB = ClusterStateCrdt("node-B")

        nodeA.updateTaskState("t1", TaskState.RUNNING, attemptId = "a1", assignedPeerId = "node-A", physicalNowMs = 1000L)
        nodeB.updateTaskState("t1", TaskState.SUCCEEDED, attemptId = "a1", assignedPeerId = "node-B", outputSha256 = "sha-win", physicalNowMs = 950L)

        // Even with an older physical wall clock, SUCCEEDED terminal state must win
        nodeA.merge(nodeB, physicalNowMs = 1050L)
        nodeB.merge(nodeA, physicalNowMs = 1050L)

        assertEquals(TaskState.SUCCEEDED, nodeA.getTask("t1")?.state)
        assertEquals(TaskState.SUCCEEDED, nodeB.getTask("t1")?.state)
        assertEquals("sha-win", nodeA.getTask("t1")?.outputSha256)
    }

    @Test
    fun testHlcCausalOrdering() {
        val c1 = HlcTimestamp(1000L, 0, "A")
        val c2 = HlcTimestamp.tick(c1, 1000L)
        assertTrue(c2 > c1)
        assertEquals(1, c2.logical)

        val merged = HlcTimestamp.receive(c2, HlcTimestamp(1200L, 3, "B"), 1100L)
        assertEquals(1200L, merged.wallMs)
        assertEquals(4, merged.logical)
    }

    @Test
    fun testDeterministicCoordinatorFailoverElection() {
        val candidates = listOf(
            FailoverCandidate("peer-1", "OldPhone", batteryPct = 25, isCharging = false, ThermalState.SEVERE, uptimeMs = 50000L),
            FailoverCandidate("peer-2", "Flagship", batteryPct = 88, isCharging = true, ThermalState.NORMAL, uptimeMs = 30000L),
            FailoverCandidate("peer-3", "Overheated", batteryPct = 95, isCharging = true, ThermalState.CRITICAL, uptimeMs = 90000L)
        )

        val result = CoordinatorFailoverManager.electNewCoordinator(candidates, currentEpochTerm = 1L)
        assertNotNull(result)
        assertEquals("peer-2", result!!.electedCoordinatorId)
        assertEquals(2L, result.epochTerm)
    }

    @Test
    fun testNoEligibleFailoverWhenAllCritical() {
        val candidates = listOf(
            FailoverCandidate("peer-1", "Hot1", batteryPct = 90, isCharging = true, ThermalState.CRITICAL, uptimeMs = 1000L)
        )
        assertNull(CoordinatorFailoverManager.electNewCoordinator(candidates, 1L))
    }
}
