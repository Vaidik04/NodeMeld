package org.swarmos.domain.model

import kotlinx.serialization.Serializable

/**
 * Task state machine states.
 */
enum class TaskState {
    CREATED,
    QUEUED,
    OFFERED,
    ACCEPTED,
    RUNNING,
    SUCCEEDED,
    FAILED,
    CANCEL_REQUESTED,
    CANCELED;

    val isTerminal: Boolean
        get() = this == SUCCEEDED || this == FAILED || this == CANCELED

    val isActive: Boolean
        get() = this == OFFERED || this == ACCEPTED || this == RUNNING
}

/**
 * Swarm role of this device for the active session.
 */
enum class SwarmRole {
    COORDINATOR,
    WORKER
}

/**
 * Session operational state.
 */
enum class SessionState {
    ACTIVE,
    PAUSED,
    STOPPING,
    STOPPED,
    INTERRUPTED
}

/**
 * Peer connection status.
 */
enum class ConnectionState {
    DISCOVERED,
    CONNECTING,
    AUTHENTICATING, // Digits displayed
    CONNECTED,
    REJECTED,
    DISCONNECTED
}

/**
 * Supported task types.
 */
object TaskTypes {
    const val OCR_MLKIT = "TASK_TYPE_OCR_MLKIT"
}

/**
 * Supported OCR scripts.
 */
enum class OcrScript {
    LATIN,
    DEVANAGARI,
    UNKNOWN
}

/**
 * Core Task domain representation.
 */
data class Task(
    val taskId: String,
    val sessionId: String,
    val localInputPath: String,
    val inputSizeBytes: Long,
    val inputSha256: String,
    val taskType: String = TaskTypes.OCR_MLKIT,
    val state: TaskState = TaskState.CREATED,
    val assignedPeerId: String? = null,
    val currentAttempt: Int = 0,
    val currentAttemptId: String? = null,
    val leaseDeadlineMs: Long = 0L,
    val progressStage: String? = null,
    val failureCode: String? = null,
    val resultSha256: String? = null,
    val resultText: String? = null,
    val processingDurationMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)

/**
 * Connected peer domain model.
 */
data class Peer(
    val peerId: String, // Session-scoped ephemeral ID
    val endpointId: String, // Nearby endpoint ID
    val alias: String,
    val role: SwarmRole = SwarmRole.WORKER,
    val connectionState: ConnectionState = ConnectionState.DISCOVERED,
    val authDigits: String? = null,
    val appVersion: String? = null,
    val protocolVersion: Int = 1,
    val supportedTaskTypes: List<String> = emptyList(),
    val supportedScripts: List<OcrScript> = emptyList(),
    val maxInFlightTasks: Int = 2,
    val inFlightCount: Int = 0,
    val isAvailable: Boolean = true,
    val isPaused: Boolean = false,
    val maxInputBytes: Long = 15 * 1024 * 1024,
    val lastSeenAt: Long = System.currentTimeMillis()
)

/**
 * Immutable Session model.
 */
data class Session(
    val sessionId: String,
    val role: SwarmRole,
    val state: SessionState,
    val protocolVersion: Int = 1,
    val maxWorkers: Int = 4,
    val includeCoordinatorAsWorker: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val stoppedAt: Long? = null
)

/**
 * OCR Result domain model.
 */
data class TaskResult(
    val resultId: String,
    val taskId: String,
    val attemptId: String,
    val executorVersion: String,
    val scriptUsed: OcrScript,
    val text: String,
    val inputSha256: String,
    val outputSha256: String,
    val outputSizeBytes: Long,
    val processingDurationMs: Long,
    val sourcePeerId: String,
    val acceptedAt: Long = System.currentTimeMillis()
)

/**
 * Safe Session journal event (no sensitive OCR text or private paths).
 */
data class SessionEvent(
    val id: Long = 0,
    val sessionId: String,
    val eventType: String,
    val taskId: String? = null,
    val peerId: String? = null,
    val safeCode: String? = null,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Benchmark record for comparing baseline vs swarm performance.
 */
data class BenchmarkRun(
    val runId: String,
    val timestamp: Long = System.currentTimeMillis(),
    val mode: String, // "BASELINE" or "SWARM"
    val datasetCount: Int,
    val totalBytes: Long,
    val peerCount: Int,
    val durationMs: Long,
    val successCount: Int,
    val failureCount: Int,
    val retryCount: Int,
    val speedupRatio: Double? = null,
    val throughputTasksPerSec: Double = 0.0,
    val conditions: String
)
