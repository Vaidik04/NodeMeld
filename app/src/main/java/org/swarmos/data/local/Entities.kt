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
