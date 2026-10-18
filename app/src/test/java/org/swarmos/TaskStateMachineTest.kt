package org.swarmos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.swarmos.domain.model.Task
import org.swarmos.domain.model.TaskState
import org.swarmos.domain.statemachine.TaskStateMachine
import org.swarmos.protocol.ErrorCodes

class TaskStateMachineTest {

    private lateinit var stateMachine: TaskStateMachine
    private val baseTask = Task(
        taskId = "task-123",
        sessionId = "session-abc",
        localInputPath = "/data/test.jpg",
        inputSizeBytes = 1024,
        inputSha256 = "hash123"
    )

    @Before
    fun setup() {
        stateMachine = TaskStateMachine(maxAttempts = 3)
    }

    @Test
    fun `enqueue moves task from CREATED to QUEUED`() {
        val result = stateMachine.enqueue(baseTask)
        assertTrue(result is TaskStateMachine.TransitionResult.Success)
        val task = (result as TaskStateMachine.TransitionResult.Success).updatedTask
        assertEquals(TaskState.QUEUED, task.state)
    }

    @Test
    fun `cannot enqueue task not in CREATED state`() {
        val queuedTask = baseTask.copy(state = TaskState.QUEUED)
        val result = stateMachine.enqueue(queuedTask)
        assertTrue(result is TaskStateMachine.TransitionResult.Rejected)
    }

    @Test
    fun `offerToPeer assigns peer and increments attempt count`() {
        val queuedTask = baseTask.copy(state = TaskState.QUEUED)
        val result = stateMachine.offerToPeer(queuedTask, "worker-1", nowMs = 1000L)
        assertTrue(result is TaskStateMachine.TransitionResult.Success)
        val task = (result as TaskStateMachine.TransitionResult.Success).updatedTask
        assertEquals(TaskState.OFFERED, task.state)
        assertEquals("worker-1", task.assignedPeerId)
        assertEquals(1, task.currentAttempt)
        assertNotNull(task.currentAttemptId)
        assertEquals(1000L + 15_000L, task.leaseDeadlineMs)
    }

    @Test
    fun `onAccepted transitions from OFFERED to ACCEPTED with matching attemptId`() {
        val offered = baseTask.copy(
            state = TaskState.OFFERED,
            assignedPeerId = "worker-1",
            currentAttempt = 1,
            currentAttemptId = "attempt-1"
        )
        val result = stateMachine.onAccepted(offered, "attempt-1", nowMs = 2000L)
        assertTrue(result is TaskStateMachine.TransitionResult.Success)
        val task = (result as TaskStateMachine.TransitionResult.Success).updatedTask
        assertEquals(TaskState.ACCEPTED, task.state)
        assertEquals(2000L + 20_000L, task.leaseDeadlineMs)
    }

    @Test
    fun `onAccepted rejected if attemptId does not match`() {
        val offered = baseTask.copy(
            state = TaskState.OFFERED,
            assignedPeerId = "worker-1",
            currentAttempt = 1,
            currentAttemptId = "attempt-1"
        )
        val result = stateMachine.onAccepted(offered, "wrong-attempt")
        assertTrue(result is TaskStateMachine.TransitionResult.Rejected)
    }

    @Test
    fun `onStarted transitions to RUNNING with extended lease`() {
        val accepted = baseTask.copy(
            state = TaskState.ACCEPTED,
            assignedPeerId = "worker-1",
            currentAttempt = 1,
            currentAttemptId = "attempt-1"
        )
        val result = stateMachine.onStarted(accepted, "attempt-1", nowMs = 5000L)
        assertTrue(result is TaskStateMachine.TransitionResult.Success)
        val task = (result as TaskStateMachine.TransitionResult.Success).updatedTask
        assertEquals(TaskState.RUNNING, task.state)
        assertEquals(5000L + 120_000L, task.leaseDeadlineMs)
    }

    @Test
    fun `onSucceeded marks task SUCCEEDED with result payload`() {
        val running = baseTask.copy(
            state = TaskState.RUNNING,
            assignedPeerId = "worker-1",
            currentAttempt = 1,
            currentAttemptId = "attempt-1"
        )
        val result = stateMachine.onSucceeded(
            running,
            "attempt-1",
            resultSha256 = "resulthash",
            resultText = "Invoice Total: $120.00",
            durationMs = 450L,
            nowMs = 6000L
        )
        assertTrue(result is TaskStateMachine.TransitionResult.Success)
        val task = (result as TaskStateMachine.TransitionResult.Success).updatedTask
        assertEquals(TaskState.SUCCEEDED, task.state)
        assertEquals("Invoice Total: $120.00", task.resultText)
        assertEquals(450L, task.processingDurationMs)
        assertEquals(6000L, task.completedAt)
    }

    @Test
    fun `retryable error requeues when attempts remain`() {
        val running = baseTask.copy(
            state = TaskState.RUNNING,
            assignedPeerId = "worker-1",
            currentAttempt = 1,
            currentAttemptId = "attempt-1"
        )
        val result = stateMachine.handleFailureOrTimeout(
            running,
            failureCode = ErrorCodes.LEASE_EXPIRED,
            isRetryable = true,
            nowMs = 7000L
        )
        assertTrue(result is TaskStateMachine.TransitionResult.Success)
        val task = (result as TaskStateMachine.TransitionResult.Success).updatedTask
        assertEquals(TaskState.QUEUED, task.state)
        assertEquals(null, task.assignedPeerId)
        assertEquals(null, task.currentAttemptId)
    }

    @Test
    fun `terminal error transitions immediately to FAILED`() {
        val running = baseTask.copy(
            state = TaskState.RUNNING,
            assignedPeerId = "worker-1",
            currentAttempt = 1,
            currentAttemptId = "attempt-1"
        )
        val result = stateMachine.handleFailureOrTimeout(
            running,
            failureCode = ErrorCodes.INPUT_CORRUPT,
            isRetryable = false,
            nowMs = 7000L
        )
        assertTrue(result is TaskStateMachine.TransitionResult.Success)
        val task = (result as TaskStateMachine.TransitionResult.Success).updatedTask
        assertEquals(TaskState.FAILED, task.state)
        assertEquals(ErrorCodes.INPUT_CORRUPT, task.failureCode)
    }

    @Test
    fun `retryable error transitions to FAILED when max attempts exhausted`() {
        val running = baseTask.copy(
            state = TaskState.RUNNING,
            assignedPeerId = "worker-1",
            currentAttempt = 3, // Exhausted
            currentAttemptId = "attempt-3"
        )
        val result = stateMachine.handleFailureOrTimeout(
            running,
            failureCode = ErrorCodes.OCR_FAILED,
            isRetryable = true,
            nowMs = 7000L
        )
        assertTrue(result is TaskStateMachine.TransitionResult.Success)
        val task = (result as TaskStateMachine.TransitionResult.Success).updatedTask
        assertEquals(TaskState.FAILED, task.state)
    }

    @Test
    fun `cancellation request transitions to CANCEL_REQUESTED and CANCELED`() {
        val running = baseTask.copy(state = TaskState.RUNNING)
        val cancelReq = stateMachine.requestCancel(running)
        assertTrue(cancelReq is TaskStateMachine.TransitionResult.Success)
        val cancelReqTask = (cancelReq as TaskStateMachine.TransitionResult.Success).updatedTask
        assertEquals(TaskState.CANCEL_REQUESTED, cancelReqTask.state)

        val confirm = stateMachine.confirmCancel(cancelReqTask)
        assertTrue(confirm is TaskStateMachine.TransitionResult.Success)
        assertEquals(TaskState.CANCELED, (confirm as TaskStateMachine.TransitionResult.Success).updatedTask.state)
    }
}
