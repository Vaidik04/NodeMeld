package org.swarmos.domain.statemachine

import org.swarmos.domain.model.Task
import org.swarmos.domain.model.TaskState
import java.util.UUID

/**
 * Pure, deterministic Task State Machine.
 * Enforces valid transitions and transitions tasks according to NodeMeld protocol.
 */
class TaskStateMachine(
    private val maxAttempts: Int = 3,
    private val offerTimeoutMs: Long = 15_000L,
    private val acceptToStartTimeoutMs: Long = 20_000L,
    private val runningLeaseDurationMs: Long = 120_000L
) {

    sealed class TransitionResult {
        data class Success(val updatedTask: Task) : TransitionResult()
        data class Rejected(val reason: String) : TransitionResult()
    }

    /**
     * Move task from CREATED to QUEUED.
     */
    fun enqueue(task: Task, nowMs: Long = System.currentTimeMillis()): TransitionResult {
        if (task.state != TaskState.CREATED) {
            return TransitionResult.Rejected("Cannot enqueue task in state ${task.state}")
        }
        return TransitionResult.Success(
            task.copy(
                state = TaskState.QUEUED,
                updatedAt = nowMs
            )
        )
    }

    /**
     * Offer task to a peer. Generates a new unique attempt ID.
     */
    fun offerToPeer(
        task: Task,
        peerId: String,
        nowMs: Long = System.currentTimeMillis()
    ): TransitionResult {
        if (task.state != TaskState.QUEUED) {
            return TransitionResult.Rejected("Cannot offer task in state ${task.state}, must be QUEUED")
        }
        if (task.currentAttempt >= maxAttempts) {
            return TransitionResult.Rejected("Task attempts exhausted (${task.currentAttempt}/$maxAttempts)")
        }

        val attemptId = UUID.randomUUID().toString()
        val nextAttempt = task.currentAttempt + 1
        val leaseDeadline = nowMs + offerTimeoutMs

        return TransitionResult.Success(
            task.copy(
                state = TaskState.OFFERED,
                assignedPeerId = peerId,
                currentAttempt = nextAttempt,
                currentAttemptId = attemptId,
                leaseDeadlineMs = leaseDeadline,
                progressStage = "OFFERED",
                updatedAt = nowMs
            )
        )
    }

    /**
     * Worker accepts the offer.
     */
    fun onAccepted(
        task: Task,
        attemptId: String,
        nowMs: Long = System.currentTimeMillis()
    ): TransitionResult {
        if (task.state != TaskState.OFFERED) {
            return TransitionResult.Rejected("Cannot accept task in state ${task.state}")
        }
        if (task.currentAttemptId != attemptId) {
            return TransitionResult.Rejected("Attempt ID mismatch ($attemptId vs ${task.currentAttemptId})")
        }

        val leaseDeadline = nowMs + acceptToStartTimeoutMs
        return TransitionResult.Success(
            task.copy(
                state = TaskState.ACCEPTED,
                leaseDeadlineMs = leaseDeadline,
                progressStage = "ACCEPTED",
                updatedAt = nowMs
            )
        )
    }

    /**
     * Worker signals task processing has started.
     */
    fun onStarted(
        task: Task,
        attemptId: String,
        nowMs: Long = System.currentTimeMillis()
    ): TransitionResult {
        if (task.state != TaskState.ACCEPTED && task.state != TaskState.OFFERED) {
            return TransitionResult.Rejected("Cannot start task in state ${task.state}")
        }
        if (task.currentAttemptId != attemptId) {
            return TransitionResult.Rejected("Attempt ID mismatch ($attemptId vs ${task.currentAttemptId})")
        }

        val leaseDeadline = nowMs + runningLeaseDurationMs
        return TransitionResult.Success(
            task.copy(
                state = TaskState.RUNNING,
                leaseDeadlineMs = leaseDeadline,
                progressStage = "RUNNING",
                updatedAt = nowMs
            )
        )
    }

    /**
     * Progress heartbeat or stage update while RUNNING.
     */
    fun onProgress(
        task: Task,
        attemptId: String,
        stage: String,
        nowMs: Long = System.currentTimeMillis()
    ): TransitionResult {
        if (task.state != TaskState.RUNNING) {
            return TransitionResult.Rejected("Cannot report progress in state ${task.state}")
        }
        if (task.currentAttemptId != attemptId) {
            return TransitionResult.Rejected("Attempt ID mismatch")
        }

        // Renew running lease on progress
        val renewedLease = nowMs + runningLeaseDurationMs
        return TransitionResult.Success(
            task.copy(
                progressStage = stage,
                leaseDeadlineMs = renewedLease,
                updatedAt = nowMs
            )
        )
    }

    /**
     * Worker successfully completed task with valid result.
     */
    fun onSucceeded(
        task: Task,
        attemptId: String,
        resultSha256: String,
        resultText: String,
        durationMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): TransitionResult {
        if (task.state.isTerminal) {
            return TransitionResult.Rejected("Task already in terminal state ${task.state}")
        }
        if (task.state != TaskState.RUNNING && task.state != TaskState.ACCEPTED) {
            return TransitionResult.Rejected("Cannot succeed task in state ${task.state}")
        }
        if (task.currentAttemptId != attemptId) {
            return TransitionResult.Rejected("Attempt ID mismatch ($attemptId vs ${task.currentAttemptId})")
        }

        return TransitionResult.Success(
            task.copy(
                state = TaskState.SUCCEEDED,
                resultSha256 = resultSha256,
                resultText = resultText,
                processingDurationMs = durationMs,
                progressStage = "COMPLETED",
                completedAt = nowMs,
                updatedAt = nowMs
            )
        )
    }

    /**
     * Worker failure, rejection, lease timeout, or disconnect.
     * Evaluates retryability and either requeues or transitions to FAILED.
     */
    fun handleFailureOrTimeout(
        task: Task,
        failureCode: String,
        isRetryable: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): TransitionResult {
        if (task.state.isTerminal) {
            return TransitionResult.Rejected("Cannot fail task already in terminal state ${task.state}")
        }

        // If error is retryable and attempts remain, requeue
        if (isRetryable && task.currentAttempt < maxAttempts) {
            return TransitionResult.Success(
                task.copy(
                    state = TaskState.QUEUED,
                    assignedPeerId = null,
                    currentAttemptId = null,
                    leaseDeadlineMs = 0L,
                    progressStage = "REQUEUED",
                    failureCode = failureCode,
                    updatedAt = nowMs
                )
            )
        } else {
            // Terminal failure
            return TransitionResult.Success(
                task.copy(
                    state = TaskState.FAILED,
                    failureCode = failureCode,
                    progressStage = "FAILED",
                    completedAt = nowMs,
                    updatedAt = nowMs
                )
            )
        }
    }

    /**
     * User or coordinator requests cancellation.
     */
    fun requestCancel(task: Task, nowMs: Long = System.currentTimeMillis()): TransitionResult {
        if (task.state.isTerminal) {
            return TransitionResult.Rejected("Task is already in terminal state ${task.state}")
        }
        return TransitionResult.Success(
            task.copy(
                state = TaskState.CANCEL_REQUESTED,
                updatedAt = nowMs
            )
        )
    }

    /**
     * Confirm cancellation.
     */
    fun confirmCancel(task: Task, nowMs: Long = System.currentTimeMillis()): TransitionResult {
        if (task.state == TaskState.CANCELED) {
            return TransitionResult.Success(task)
        }
        return TransitionResult.Success(
            task.copy(
                state = TaskState.CANCELED,
                completedAt = nowMs,
                updatedAt = nowMs
            )
        )
    }

    /**
     * Calculates backoff delay based on attempt count: 2s for 1st retry, 5s for 2nd retry.
     */
    fun getBackoffDelayMs(attempt: Int): Long {
        return when (attempt) {
            1 -> 2_000L
            2 -> 5_000L
            else -> 10_000L
        }
    }
}
