package org.swarmos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.swarmos.domain.model.ConnectionState
import org.swarmos.domain.model.OcrScript
import org.swarmos.domain.model.Peer
import org.swarmos.domain.model.SwarmRole
import org.swarmos.domain.model.Task
import org.swarmos.domain.model.TaskState
import org.swarmos.domain.scheduler.SchedulerPolicy
import org.swarmos.domain.statemachine.TaskStateMachine
import org.swarmos.protocol.ErrorCodes

/**
 * Additional protocol correctness tests covering:
 * - Worker disconnect requeuing
 * - Lease expiry retry behavior
 * - Duplicate result terminal guard
 * - Cancel flow
 * - Scheduler break-even tie (no eligible peers → null decision)
 */
class ProtocolCorrectnessTest {

    private lateinit var sm: TaskStateMachine
    private lateinit var scheduler: SchedulerPolicy

    private val baseTask = Task(
        taskId = "task-proto-1",
        sessionId = "session-proto",
        localInputPath = "/data/test.jpg",
        inputSizeBytes = 2048L,
        inputSha256 = "abc123"
    )

    @Before
    fun setup() {
        sm = TaskStateMachine(maxAttempts = 3)
        scheduler = SchedulerPolicy()
    }

    // ----- State Machine -----

    @Test
    fun `worker disconnect requeues task if attempts remain`() {
        val queued = (sm.enqueue(baseTask) as TaskStateMachine.TransitionResult.Success).updatedTask
        val offered = (sm.offerToPeer(queued, "peer-A") as TaskStateMachine.TransitionResult.Success).updatedTask

        val result = sm.handleFailureOrTimeout(offered, ErrorCodes.LEASE_EXPIRED, isRetryable = true)
        assertTrue(result is TaskStateMachine.TransitionResult.Success)
        val requeued = (result as TaskStateMachine.TransitionResult.Success).updatedTask
        assertEquals(TaskState.QUEUED, requeued.state)
        assertNull(requeued.assignedPeerId)
        assertNull(requeued.currentAttemptId)
        assertEquals(1, requeued.currentAttempt) // attempt count is NOT reset on requeue
    }

    @Test
    fun `task fails permanently after max attempts exhausted`() {
        var task = baseTask
        // Simulate 3 failed attempts
        for (i in 1..3) {
            task = (sm.enqueue(task.copy(state = TaskState.CREATED, currentAttempt = i - 1)) as TaskStateMachine.TransitionResult.Success).updatedTask
            task = (sm.offerToPeer(task, "peer-X") as TaskStateMachine.TransitionResult.Success).updatedTask
        }
        // 4th failure attempt should result in terminal FAILED
        val result = sm.handleFailureOrTimeout(task, ErrorCodes.OCR_FAILED, isRetryable = true)
        assertTrue(result is TaskStateMachine.TransitionResult.Success)
        val failed = (result as TaskStateMachine.TransitionResult.Success).updatedTask
        assertEquals(TaskState.FAILED, failed.state)
        assertEquals(ErrorCodes.OCR_FAILED, failed.failureCode)
    }

    @Test
    fun `succeeded task cannot be transitioned further`() {
        var task = baseTask
        task = (sm.enqueue(task) as TaskStateMachine.TransitionResult.Success).updatedTask
        task = (sm.offerToPeer(task, "peer-A") as TaskStateMachine.TransitionResult.Success).updatedTask
        task = (sm.onAccepted(task, task.currentAttemptId!!) as TaskStateMachine.TransitionResult.Success).updatedTask
        task = (sm.onStarted(task, task.currentAttemptId!!) as TaskStateMachine.TransitionResult.Success).updatedTask
        task = (sm.onSucceeded(task, task.currentAttemptId!!, "hash-out", "text", 500L) as TaskStateMachine.TransitionResult.Success).updatedTask
        assertEquals(TaskState.SUCCEEDED, task.state)
        assertTrue(task.state.isTerminal)

        // Any further transition should be rejected
        val dup = sm.onSucceeded(task, task.currentAttemptId ?: "old", "hash2", "text2", 100L)
        assertTrue(dup is TaskStateMachine.TransitionResult.Rejected)
    }

    @Test
    fun `cancel flow transitions task to CANCELED`() {
        var task = baseTask
        task = (sm.enqueue(task) as TaskStateMachine.TransitionResult.Success).updatedTask
        task = (sm.offerToPeer(task, "peer-A") as TaskStateMachine.TransitionResult.Success).updatedTask

        val cancelReq = sm.requestCancel(task)
        assertTrue(cancelReq is TaskStateMachine.TransitionResult.Success)
        val cancelRequested = (cancelReq as TaskStateMachine.TransitionResult.Success).updatedTask
        assertEquals(TaskState.CANCEL_REQUESTED, cancelRequested.state)

        val confirmed = sm.confirmCancel(cancelRequested)
        assertTrue(confirmed is TaskStateMachine.TransitionResult.Success)
        assertEquals(TaskState.CANCELED, (confirmed as TaskStateMachine.TransitionResult.Success).updatedTask.state)
    }

    @Test
    fun `already canceled task is idempotently accepted by confirmCancel`() {
        val canceledTask = baseTask.copy(state = TaskState.CANCELED)
        val result = sm.confirmCancel(canceledTask)
        assertTrue(result is TaskStateMachine.TransitionResult.Success)
        assertEquals(TaskState.CANCELED, (result as TaskStateMachine.TransitionResult.Success).updatedTask.state)
    }

    @Test
    fun `attempt ID mismatch is rejected on accept`() {
        var task = baseTask
        task = (sm.enqueue(task) as TaskStateMachine.TransitionResult.Success).updatedTask
        task = (sm.offerToPeer(task, "peer-A") as TaskStateMachine.TransitionResult.Success).updatedTask

        val result = sm.onAccepted(task, "wrong-attempt-id")
        assertTrue(result is TaskStateMachine.TransitionResult.Rejected)
    }

    // ----- Scheduler -----

    @Test
    fun `scheduler returns null when no peers are eligible and coordinator cannot execute`() {
        val task = baseTask
        val peers = listOf(
            makePeer("peer-busy", inFlight = 2, maxInFlight = 2),
            makePeer("peer-paused", paused = true)
        )
        val decision = scheduler.selectWorker(peers, task, 0, coordinatorCanExecute = false)
        assertNull(decision)
    }

    @Test
    fun `scheduler selects peer with fewer in-flight tasks`() {
        val task = baseTask
        val peers = listOf(
            makePeer("peer-A", inFlight = 1),
            makePeer("peer-B", inFlight = 0)
        )
        val decision = scheduler.selectWorker(peers, task, 0)
        assertEquals("peer-B", decision?.selectedPeer?.peerId)
    }

    @Test
    fun `scheduler uses round-robin for tied in-flight counts`() {
        val task = baseTask
        val peers = listOf(
            makePeer("peer-A", inFlight = 0),
            makePeer("peer-B", inFlight = 0),
            makePeer("peer-C", inFlight = 0)
        )
        val d0 = scheduler.selectWorker(peers, task, 0)!!
        val d1 = scheduler.selectWorker(peers, task, d0.updatedCursor)!!
        val d2 = scheduler.selectWorker(peers, task, d1.updatedCursor)!!
        // All three should be selected in sequence
        val selected = setOf(d0.selectedPeer?.peerId, d1.selectedPeer?.peerId, d2.selectedPeer?.peerId)
        assertEquals(3, selected.size)
    }

    @Test
    fun `scheduler rejects peer with incompatible task type`() {
        val task = baseTask // uses TASK_TYPE_OCR_MLKIT
        val peers = listOf(
            makePeer("peer-wrong-type", supportedTypes = listOf("TASK_TYPE_OTHER"))
        )
        val decision = scheduler.selectWorker(peers, task, 0, coordinatorCanExecute = false)
        assertNull(decision)
    }

    @Test
    fun `scheduler rejects peer if input exceeds peer maxInputBytes`() {
        val bigTask = baseTask.copy(inputSizeBytes = 20 * 1024 * 1024L)
        val peers = listOf(
            makePeer("peer-small", maxInputBytes = 15 * 1024 * 1024L)
        )
        val decision = scheduler.selectWorker(peers, bigTask, 0, coordinatorCanExecute = false)
        assertNull(decision)
    }

    // ----- Helpers -----

    private fun makePeer(
        id: String,
        inFlight: Int = 0,
        maxInFlight: Int = 2,
        paused: Boolean = false,
        supportedTypes: List<String> = listOf(org.swarmos.domain.model.TaskTypes.OCR_MLKIT),
        maxInputBytes: Long = 15 * 1024 * 1024L
    ) = Peer(
        peerId = id,
        endpointId = "ep-$id",
        alias = id,
        role = SwarmRole.WORKER,
        connectionState = ConnectionState.CONNECTED,
        supportedTaskTypes = supportedTypes,
        supportedScripts = listOf(OcrScript.LATIN),
        maxInFlightTasks = maxInFlight,
        inFlightCount = inFlight,
        isAvailable = true,
        isPaused = paused,
        maxInputBytes = maxInputBytes
    )
}
