package org.swarmos.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey val sessionId: String,
    val role: String,
    val state: String,
    val protocolVersion: Int,
    val maxWorkers: Int,
    val includeCoordinatorAsWorker: Boolean,
    val createdAt: Long,
    val stoppedAt: Long?
)

@Entity(
    tableName = "peers",
    indices = [Index(value = ["sessionId"])]
)
data class PeerEntity(
    @PrimaryKey val peerId: String,
    val sessionId: String,
    val alias: String,
    val connectionState: String,
    val capabilitiesJson: String,
    val appVersion: String?,
    val protocolVersion: Int,
    val connectedAt: Long,
    val disconnectedAt: Long?,
    val lastSafeErrorCode: String?
)

@Entity(
    tableName = "tasks",
    indices = [
        Index(value = ["sessionId"]),
        Index(value = ["state"]),
        Index(value = ["assignedPeerId"])
    ]
)
data class TaskEntity(
    @PrimaryKey val taskId: String,
    val sessionId: String,
    val localInputPath: String,
    val inputSizeBytes: Long,
    val inputSha256: String,
    val taskType: String,
    val state: String,
    val assignedPeerId: String?,
    val currentAttempt: Int,
    val currentAttemptId: String?,
    val leaseDeadlineMs: Long,
    val progressStage: String?,
    val failureCode: String?,
    val resultSha256: String?,
    val resultText: String?,
    val processingDurationMs: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long?
)

/**
 * Per-attempt tracking record. Created each time a task is offered to a worker.
 * Allows full audit trail of retries, timings, and per-attempt outcomes.
 */
@Entity(
    tableName = "attempts",
    indices = [
        Index(value = ["taskId"]),
        Index(value = ["peerId"])
    ]
)
data class AttemptEntity(
    @PrimaryKey val attemptId: String,
    val taskId: String,
    val sessionId: String,
    val peerId: String,        // "LOCAL_COORDINATOR" for local execution
    val attemptNumber: Int,
    val state: String,         // OFFERED | ACCEPTED | RUNNING | SUCCEEDED | FAILED | CANCELED | EXPIRED
    val offeredAtMs: Long,
    val acceptedAtMs: Long?,
    val startedAtMs: Long?,
    val completedAtMs: Long?,
    val leaseDeadlineMs: Long,
    val transferBytes: Long,
    val executionDurationMs: Long,
    val failureCode: String?
)

@Entity(
    tableName = "results",
    indices = [Index(value = ["taskId"], unique = true)]
)
data class ResultEntity(
    @PrimaryKey val resultId: String,
    val taskId: String,
    val attemptId: String,
    val executorVersion: String,
    val scriptUsed: String,
    val text: String,
    val inputSha256: String,
    val outputSha256: String,
    val outputSizeBytes: Long,
    val processingDurationMs: Long,
    val sourcePeerId: String,
    val verificationLevel: String = "TRANSFER_VALIDATED",
    val acceptedAt: Long
)

@Entity(
    tableName = "session_events",
    indices = [Index(value = ["sessionId"])]
)
data class SessionEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val eventType: String,
    val taskId: String?,
    val peerId: String?,
    val safeCode: String?,
    val message: String,
    val timestamp: Long
)

@Entity(tableName = "benchmarks")
data class BenchmarkRunEntity(
    @PrimaryKey val runId: String,
    val timestamp: Long,
    val mode: String,
    val datasetCount: Int,
    val totalBytes: Long,
    val peerCount: Int,
    val durationMs: Long,
    val successCount: Int,
    val failureCount: Int,
    val retryCount: Int,
    val speedupRatio: Double?,
    val throughputTasksPerSec: Double,
    val conditions: String
)

@Entity(tableName = "workflow_definitions")
data class WorkflowDefinitionEntity(
    @PrimaryKey val workflowId: String,
    val version: Int,
    val title: String,
    val description: String,
    val serializedJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "workflow_runs")
data class WorkflowRunEntity(
    @PrimaryKey val runId: String,
    val workflowId: String,
    val state: String,
    val startedAt: Long,
    val completedAt: Long?
)

@Entity(
    tableName = "workflow_node_runs",
    primaryKeys = ["runId", "nodeId"]
)
data class WorkflowNodeRunEntity(
    val runId: String,
    val nodeId: String,
    val taskId: String?,
    val state: String,
    val outputArtifact: String?,
    val failureCode: String?,
    val updatedAt: Long
)

/**
 * Isolated Digital Twin simulation persistence.
 * Note: `isSimulated` is hardcoded true and cannot be unioned with live runs.
 */
@Entity(tableName = "simulations")
data class SimulationRunEntity(
    @PrimaryKey val runId: String,
    val seed: Long,
    val strategyName: String,
    val workerCount: Int,
    val taskCount: Int,
    val makespanVirtualMs: Long,
    val throughputTasksPerVirtualSec: Double,
    val retriesCount: Int,
    val failedTasksCount: Int,
    val wastedWorkCount: Int,
    val isSimulated: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "federated_rounds")
data class FederatedRoundEntity(
    @PrimaryKey val roundNumber: Int,
    val modelVersion: Int,
    val participatingPeers: Int,
    val weightsJson: String,
    val meanLoss: Double,
    val timestamp: Long = System.currentTimeMillis()
)
