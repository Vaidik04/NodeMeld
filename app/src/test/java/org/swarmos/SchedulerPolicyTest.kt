package org.swarmos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.swarmos.domain.model.ConnectionState
import org.swarmos.domain.model.Peer
import org.swarmos.domain.model.Task
import org.swarmos.domain.model.TaskTypes
import org.swarmos.domain.scheduler.SchedulerPolicy

class SchedulerPolicyTest {

    private lateinit var scheduler: SchedulerPolicy

    private val sampleTask = Task(
        taskId = "task-1",
        sessionId = "session-1",
        localInputPath = "/path/test.jpg",
        inputSizeBytes = 2 * 1024 * 1024L, // 2 MiB
        inputSha256 = "hash123",
        taskType = TaskTypes.OCR_MLKIT
    )

    private val basePeer = Peer(
        peerId = "peer-1",
        endpointId = "ep-1",
        alias = "Pixel 6",
        connectionState = ConnectionState.CONNECTED,
        protocolVersion = 1,
        supportedTaskTypes = listOf(TaskTypes.OCR_MLKIT),
        maxInFlightTasks = 2,
        inFlightCount = 0,
        isAvailable = true,
        isPaused = false,
        maxInputBytes = 15 * 1024 * 1024L
    )

    @Before
    fun setup() {
        scheduler = SchedulerPolicy()
    }

    @Test
    fun `isEligible returns true for fully compliant connected peer`() {
        assertTrue(scheduler.isEligible(basePeer, sampleTask))
    }

    @Test
    fun `isEligible returns false if peer is disconnected`() {
        val disconnected = basePeer.copy(connectionState = ConnectionState.DISCONNECTED)
        assertFalse(scheduler.isEligible(disconnected, sampleTask))
    }

    @Test
    fun `isEligible returns false if peer is paused`() {
        val paused = basePeer.copy(isPaused = true)
        assertFalse(scheduler.isEligible(paused, sampleTask))
    }

    @Test
    fun `isEligible returns false if peer in-flight limit reached`() {
        val full = basePeer.copy(inFlightCount = 2, maxInFlightTasks = 2)
        assertFalse(scheduler.isEligible(full, sampleTask))
    }

    @Test
    fun `isEligible returns false if task exceeds peer input limit`() {
        val largeTask = sampleTask.copy(inputSizeBytes = 20 * 1024 * 1024L)
        assertFalse(scheduler.isEligible(basePeer, largeTask))
    }

    @Test
    fun `isEligible returns false if peer does not support task type`() {
        val unsupportedPeer = basePeer.copy(supportedTaskTypes = emptyList())
        assertFalse(scheduler.isEligible(unsupportedPeer, sampleTask))
    }

    @Test
    fun `selectWorker selects worker with fewest in-flight tasks`() {
        val busyWorker = basePeer.copy(peerId = "p1", alias = "Busy", inFlightCount = 1)
        val freeWorker = basePeer.copy(peerId = "p2", alias = "Free", inFlightCount = 0)

        val decision = scheduler.selectWorker(listOf(busyWorker, freeWorker), sampleTask, currentRotationCursor = 0)
        assertNotNull(decision)
        assertEquals("p2", decision!!.selectedPeer?.peerId)
        assertTrue(decision.rationale.contains("least in-flight (0)"))
    }

    @Test
    fun `selectWorker breaks ties using round-robin cursor`() {
        val workerA = basePeer.copy(peerId = "pA", alias = "Phone A", inFlightCount = 0)
        val workerB = basePeer.copy(peerId = "pB", alias = "Phone B", inFlightCount = 0)
        val workers = listOf(workerA, workerB)

        // First selection at cursor 0
        val decision0 = scheduler.selectWorker(workers, sampleTask, currentRotationCursor = 0)
        assertNotNull(decision0)
        assertEquals("pA", decision0!!.selectedPeer?.peerId)
        assertEquals(1, decision0.updatedCursor)

        // Second selection at cursor 1
        val decision1 = scheduler.selectWorker(workers, sampleTask, currentRotationCursor = 1)
        assertNotNull(decision1)
        assertEquals("pB", decision1!!.selectedPeer?.peerId)
        assertEquals(2, decision1.updatedCursor)
    }

    @Test
    fun `selectWorker returns null if no workers are eligible and coordinator cannot execute`() {
        val busyWorker = basePeer.copy(inFlightCount = 2, maxInFlightTasks = 2)
        val decision = scheduler.selectWorker(listOf(busyWorker), sampleTask, currentRotationCursor = 0, coordinatorCanExecute = false)
        assertNull(decision)
    }

    @Test
    fun `cost-aware strategy prefers local execution when remote cost exceeds local cost significantly`() {
        // Very large task where transfer overhead dominates
        val largeTask = sampleTask.copy(inputSizeBytes = 12 * 1024 * 1024L)
        val remotePeer = basePeer.copy(inFlightCount = 1)
        val decision = scheduler.selectWorker(
            candidates = listOf(remotePeer),
            task = largeTask,
            currentRotationCursor = 0,
            strategy = org.swarmos.domain.scheduler.SchedulerStrategy.COST_AWARE,
            coordinatorCanExecute = true
        )
        assertNotNull(decision)
        assertTrue(decision!!.preferLocal)
        assertNull(decision.selectedPeer)
        assertTrue(decision.rationale.contains("Cost-aware break-even"))
    }
}
