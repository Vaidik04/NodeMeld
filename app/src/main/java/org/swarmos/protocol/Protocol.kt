package org.swarmos.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets

object ProtocolLimits {
    const val PROTOCOL_VERSION = 1
    const val METADATA_HARD_CAP_BYTES = 16 * 1024 // 16 KiB
    const val MAX_INPUT_IMAGE_BYTES = 15 * 1024 * 1024L // 15 MiB
    const val MAX_INPUT_PIXELS = 40_000_000L // 40 Megapixels
    const val MAX_IMAGE_EDGE_PX = 2560
    const val MAX_BATCH_SIZE = 100
    const val MAX_QUEUED_TASKS = 200
    const val MAX_IN_FLIGHT_PER_WORKER = 2
    const val MAX_WORKERS = 4
    const val OFFER_TIMEOUT_MS = 15_000L
    const val ACCEPT_TIMEOUT_MS = 20_000L
    const val RUNNING_LEASE_MS = 120_000L
    const val MAX_ATTEMPTS = 3
}

object ErrorCodes {
    const val PROTOCOL_INCOMPATIBLE = "protocol_incompatible"
    const val UNSUPPORTED_TASK_TYPE = "unsupported_task_type"
    const val PAYLOAD_TOO_LARGE = "payload_too_large"
    const val PAYLOAD_HASH_MISMATCH = "payload_hash_mismatch"
    const val INPUT_INVALID = "input_invalid"
    const val INPUT_CORRUPT = "input_corrupt"
    const val IMAGE_TOO_LARGE = "image_too_large"
    const val STORAGE_LOW = "storage_low"
    const val WORKER_BUSY = "worker_busy"
    const val WORKER_PAUSED = "worker_paused"
    const val OCR_FAILED = "ocr_failed"
    const val OCR_SCRIPT_UNSUPPORTED = "ocr_script_unsupported"
    const val CANCELED = "canceled"
    const val LEASE_EXPIRED = "lease_expired"
    const val SESSION_MISMATCH = "session_mismatch"
    const val UNKNOWN_TASK = "unknown_task"
    const val UNKNOWN_ATTEMPT = "unknown_attempt"
    const val DUPLICATE_RESULT = "duplicate_result"
    const val LATE_RESULT = "late_result"
    const val MALFORMED_MESSAGE = "malformed_message"
    const val RATE_LIMITED = "rate_limited"
    const val INTERNAL_ERROR = "internal_error"

    fun isRetryable(code: String): Boolean {
        return when (code) {
            PAYLOAD_HASH_MISMATCH,
            STORAGE_LOW,
            WORKER_BUSY,
            WORKER_PAUSED,
            OCR_FAILED,
            LEASE_EXPIRED,
            RATE_LIMITED,
            INTERNAL_ERROR -> true
            else -> false
        }
    }
}

enum class MessageType {
    HELLO,
    CAPABILITIES,
    TASK_OFFER,
    TASK_ACCEPT,
    TASK_REJECT,
    TASK_START,
    TASK_PROGRESS,
    TASK_RESULT,
    RESULT_ACK,
    TASK_CANCEL,
    CANCEL_ACK,
    HEARTBEAT,
    ERROR,
    SESSION_STOP
}

@Serializable
data class Envelope(
    val type: MessageType,
    val messageId: String,
    val protocolVersion: Int = ProtocolLimits.PROTOCOL_VERSION,
    val sessionId: String,
    val senderPeerId: String,
    val sentAt: Long,
    val payloadJson: String
)

@Serializable
data class HelloPayload(
    val alias: String,
    val appVersion: String,
    val appVersionCode: Int,
    val role: String // "COORDINATOR" or "WORKER"
)

@Serializable
data class CapabilitiesPayload(
    val supportedTaskTypes: List<String>,
    val supportedOcrScripts: List<String>,
    val maxInputBytes: Long,
    val maxInputPixels: Long,
    val maxInFlightTasks: Int,
    val isAvailable: Boolean,
    val batteryPercentHint: Int = -1,
    val isThermalThrottledHint: Boolean = false
)

@Serializable
data class TaskOfferPayload(
    val taskId: String,
    val attemptId: String,
    val taskType: String,
    val inputSizeBytes: Long,
    val inputSha256: String,
    val declaredWidthHint: Int = 0,
    val declaredHeightHint: Int = 0,
    val declaredMimeHint: String? = null,
    val leaseDeadlineMs: Long
)

@Serializable
data class TaskAcceptPayload(
    val taskId: String,
    val attemptId: String
)

@Serializable
data class TaskRejectPayload(
    val taskId: String,
    val attemptId: String,
    val reasonCode: String
)

@Serializable
data class TaskStartPayload(
    val taskId: String,
    val attemptId: String,
    val startedAt: Long
)

@Serializable
data class TaskProgressPayload(
    val taskId: String,
    val attemptId: String,
    val stage: String,
    val timestamp: Long
)

@Serializable
data class TaskResultPayload(
    val taskId: String,
    val attemptId: String,
    val success: Boolean,
    val outputSha256: String? = null,
    val outputSizeBytes: Long = 0L,
    val processingDurationMs: Long = 0L,
    val executorVersion: String = "",
    val scriptUsed: String = "LATIN",
    val text: String = "",
    val errorCode: String? = null,
    val errorMessage: String? = null
)

@Serializable
data class ResultAckPayload(
    val taskId: String,
    val attemptId: String,
    val accepted: Boolean,
    val rejectionCode: String? = null
)

@Serializable
data class TaskCancelPayload(
    val taskId: String,
    val attemptId: String,
    val reason: String
)

@Serializable
data class CancelAckPayload(
    val taskId: String,
    val attemptId: String
)

@Serializable
data class HeartbeatPayload(
    val timestamp: Long
)

@Serializable
data class ErrorPayload(
    val code: String,
    val description: String
)

@Serializable
data class SessionStopPayload(
    val reason: String
)

/**
 * Protocol codec utilities.
 */
object ProtocolCodec {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = false
    }

    fun serializeEnvelope(envelope: Envelope): ByteArray {
        val jsonStr = json.encodeToString(envelope)
        val bytes = jsonStr.toByteArray(StandardCharsets.UTF_8)
        if (bytes.size > ProtocolLimits.METADATA_HARD_CAP_BYTES) {
            throw IllegalArgumentException("Envelope exceeded ${ProtocolLimits.METADATA_HARD_CAP_BYTES} bytes limit (size: ${bytes.size})")
        }
        return bytes
    }

    fun deserializeEnvelope(bytes: ByteArray): Envelope {
        if (bytes.size > ProtocolLimits.METADATA_HARD_CAP_BYTES) {
            throw IllegalArgumentException("Incoming message exceeds ${ProtocolLimits.METADATA_HARD_CAP_BYTES} bytes cap (got ${bytes.size})")
        }
        val jsonStr = String(bytes, StandardCharsets.UTF_8)
        return json.decodeFromString(jsonStr)
    }

    inline fun <reified T> encodePayload(payload: T): String {
        return json.encodeToString(payload)
    }

    inline fun <reified T> decodePayload(payloadJson: String): T {
        return json.decodeFromString(payloadJson)
    }
}
