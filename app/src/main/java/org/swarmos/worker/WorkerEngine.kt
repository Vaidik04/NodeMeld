package org.swarmos.worker

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.swarmos.domain.model.ConnectionState
import org.swarmos.domain.model.OcrScript
import org.swarmos.domain.model.SwarmRole
import org.swarmos.domain.scheduler.HardwareTelemetryCollector
import org.swarmos.executor.ExecutorRegistry
import org.swarmos.executor.ExecutorResult
import org.swarmos.protocol.CapabilitiesPayload
import org.swarmos.protocol.Envelope
import org.swarmos.protocol.ErrorCodes
import org.swarmos.protocol.HelloPayload
import org.swarmos.protocol.MessageType
import org.swarmos.protocol.ProtocolCodec
import org.swarmos.protocol.ProtocolLimits
import org.swarmos.protocol.ResultAckPayload
import org.swarmos.protocol.TaskAcceptPayload
import org.swarmos.protocol.TaskCancelPayload
import org.swarmos.protocol.CancelAckPayload
import org.swarmos.protocol.TaskOfferPayload
import org.swarmos.protocol.TaskProgressPayload
import org.swarmos.protocol.TaskRejectPayload
import org.swarmos.protocol.TaskResultPayload
import org.swarmos.protocol.TaskStartPayload
import org.swarmos.security.HashUtils
import org.swarmos.security.SafeLogger
import org.swarmos.security.TempFileManager
import org.swarmos.transport.NearbyTransport
import org.swarmos.transport.TransportEvent
import java.io.File
import java.util.UUID

data class DiscoveredCoordinator(
    val endpointId: String,
    val endpointName: String,
    val serviceId: String
)

class WorkerEngine(
    private val context: Context,
    private val transport: NearbyTransport,
    private val tempFileManager: TempFileManager,
    private val executorRegistry: ExecutorRegistry,
    private val scope: CoroutineScope
) {
    private var localPeerId = UUID.randomUUID().toString()
    private var localAlias = "Worker"
    private var coordinatorEndpointId: String? = null
    private var activeSessionId: String? = null

    private var eventConsumerJob: Job? = null

    private val _discoveredCoordinators = MutableStateFlow<List<DiscoveredCoordinator>>(emptyList())
    val discoveredCoordinators: StateFlow<List<DiscoveredCoordinator>> = _discoveredCoordinators.asStateFlow()

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _pendingAuthDigit = MutableStateFlow<Pair<String, String>?>(null)
    val pendingAuthDigit: StateFlow<Pair<String, String>?> = _pendingAuthDigit.asStateFlow()

    private val _isWorkerPaused = MutableStateFlow(false)
    val isWorkerPaused: StateFlow<Boolean> = _isWorkerPaused.asStateFlow()

    private val _completedTaskCount = MutableStateFlow(0)
    val completedTaskCount: StateFlow<Int> = _completedTaskCount.asStateFlow()

    private val _currentProcessingStage = MutableStateFlow<String?>("Standing by")
    val currentProcessingStage: StateFlow<String?> = _currentProcessingStage.asStateFlow()

    // Track pending task offers awaiting file payloads: taskId -> offer
    private val pendingOffers = mutableMapOf<String, TaskOfferPayload>()
    private val telemetryCollector = HardwareTelemetryCollector(context)

    fun startDiscovery(alias: String) {
        localAlias = alias
        localPeerId = UUID.randomUUID().toString()
        _discoveredCoordinators.value = emptyList()
        _connectionState.value = ConnectionState.DISCOVERED

        startEventConsumer()

        scope.launch(Dispatchers.IO) {
            transport.startDiscovery()
        }
    }

    fun stopDiscovery() {
        scope.launch(Dispatchers.IO) {
            transport.stopDiscovery()
            _discoveredCoordinators.value = emptyList()
            _connectionState.value = ConnectionState.DISCONNECTED
        }
    }

    fun connectToCoordinator(endpointId: String) {
        scope.launch(Dispatchers.IO) {
            _connectionState.value = ConnectionState.CONNECTING
            transport.requestConnection(localAlias, endpointId)
        }
    }

    fun confirmAuthDigits(endpointId: String, accept: Boolean) {
        _pendingAuthDigit.value = null
        scope.launch(Dispatchers.IO) {
            if (accept) {
                transport.acceptConnection(endpointId)
            } else {
                transport.rejectConnection(endpointId)
                _connectionState.value = ConnectionState.REJECTED
            }
        }
    }

    fun setPaused(paused: Boolean) {
        _isWorkerPaused.value = paused
        // Send updated capabilities
        val endpoint = coordinatorEndpointId ?: return
        scope.launch(Dispatchers.IO) {
            sendCapabilities(endpoint)
        }
    }

    private fun startEventConsumer() {
        eventConsumerJob?.cancel()
        eventConsumerJob = scope.launch(Dispatchers.IO) {
            transport.events.collect { event ->
                handleTransportEvent(event)
            }
        }
    }

    private suspend fun handleTransportEvent(event: TransportEvent) {
        when (event) {
            is TransportEvent.EndpointFound -> {
                val current = _discoveredCoordinators.value.toMutableList()
                if (current.none { it.endpointId == event.endpointId }) {
                    current.add(DiscoveredCoordinator(event.endpointId, event.endpointName, event.serviceId))
                    _discoveredCoordinators.value = current
                }
            }
            is TransportEvent.EndpointLost -> {
                val current = _discoveredCoordinators.value.toMutableList()
                current.removeAll { it.endpointId == event.endpointId }
                _discoveredCoordinators.value = current
            }
            is TransportEvent.ConnectionInitiated -> {
                _connectionState.value = ConnectionState.AUTHENTICATING
                _pendingAuthDigit.value = Pair(event.endpointId, event.authDigits)
            }
            is TransportEvent.ConnectionResult -> {
                _pendingAuthDigit.value = null
                if (event.statusCode == 0) {
                    coordinatorEndpointId = event.endpointId
                    _connectionState.value = ConnectionState.CONNECTED
                    sendHello(event.endpointId)
                    sendCapabilities(event.endpointId)
                } else {
                    _connectionState.value = ConnectionState.DISCONNECTED
                }
            }
            is TransportEvent.Disconnected -> {
                if (event.endpointId == coordinatorEndpointId) {
                    coordinatorEndpointId = null
                    _connectionState.value = ConnectionState.DISCONNECTED
                    pendingOffers.clear()
                }
            }
            is TransportEvent.PayloadReceived -> {
                if (event.bytes != null) {
                    handleIncomingEnvelope(event.endpointId, event.bytes)
                } else if (event.file != null) {
                    handleIncomingFilePayload(event.endpointId, event.file)
                }
            }
            else -> {}
        }
    }

    private suspend fun sendHello(endpointId: String) {
        val hello = HelloPayload(
            alias = localAlias,
            appVersion = "1.0.0",
            appVersionCode = 1,
            role = SwarmRole.WORKER.name
        )
        // Use the session ID from the coordinator's first message if available;
        // otherwise use a placeholder that the coordinator will fill in from its side.
        val sessionIdToUse = activeSessionId ?: "PENDING_SESSION_HANDSHAKE"
        val envelope = Envelope(
            type = MessageType.HELLO,
            messageId = UUID.randomUUID().toString(),
            protocolVersion = ProtocolLimits.PROTOCOL_VERSION,
            sessionId = sessionIdToUse,
            senderPeerId = localPeerId,
            sentAt = System.currentTimeMillis(),
            payloadJson = ProtocolCodec.encodePayload(hello)
        )
        transport.sendBytes(endpointId, ProtocolCodec.serializeEnvelope(envelope))
    }

    private suspend fun sendCapabilities(endpointId: String) {
        val health = telemetryCollector.evaluateCurrentHealth(ProtocolLimits.MAX_IN_FLIGHT_PER_WORKER)
        val caps = CapabilitiesPayload(
            supportedTaskTypes = executorRegistry.getAllSupportedTaskTypes(),
            supportedOcrScripts = listOf(OcrScript.LATIN.name, OcrScript.DEVANAGARI.name),
            maxInputBytes = ProtocolLimits.MAX_INPUT_IMAGE_BYTES,
            maxInputPixels = ProtocolLimits.MAX_INPUT_PIXELS,
            maxInFlightTasks = health.allowedMaxInFlight.coerceAtLeast(1),
            isAvailable = !_isWorkerPaused.value && !health.shouldPause
        )
        val envelope = Envelope(
            type = MessageType.CAPABILITIES,
            messageId = UUID.randomUUID().toString(),
            protocolVersion = ProtocolLimits.PROTOCOL_VERSION,
            sessionId = activeSessionId ?: "",
            senderPeerId = localPeerId,
            sentAt = System.currentTimeMillis(),
            payloadJson = ProtocolCodec.encodePayload(caps)
        )
        transport.sendBytes(endpointId, ProtocolCodec.serializeEnvelope(envelope))
    }

    private suspend fun handleIncomingEnvelope(endpointId: String, bytes: ByteArray) {
        val envelope = try {
            ProtocolCodec.deserializeEnvelope(bytes)
        } catch (e: Exception) {
            SafeLogger.w("WorkerEngine", "decode_failed: ${e.message}")
            return
        }

        activeSessionId = envelope.sessionId

        when (envelope.type) {
            MessageType.TASK_OFFER -> {
                val offer = ProtocolCodec.decodePayload<TaskOfferPayload>(envelope.payloadJson)
                handleTaskOffer(endpointId, offer)
            }
            MessageType.RESULT_ACK -> {
                val ack = ProtocolCodec.decodePayload<ResultAckPayload>(envelope.payloadJson)
                SafeLogger.i("WorkerEngine", "result_ack", "taskId=${ack.taskId.take(8)}, accepted=${ack.accepted}")
                // Clean up any remaining temp files
                tempFileManager.purgeTemporaryFiles()
            }
            MessageType.TASK_CANCEL -> {
                val cancelMsg = ProtocolCodec.decodePayload<TaskCancelPayload>(envelope.payloadJson)
                SafeLogger.i("WorkerEngine", "task_cancel_received", "taskId=${cancelMsg.taskId.take(8)}")
                pendingOffers.remove(cancelMsg.taskId)
                val cancelAck = CancelAckPayload(taskId = cancelMsg.taskId, attemptId = cancelMsg.attemptId)
                val cancelAckJson = ProtocolCodec.encodePayload<CancelAckPayload>(cancelAck)
                val ackEnvelope = Envelope(
                    type = MessageType.CANCEL_ACK,
                    messageId = UUID.randomUUID().toString(),
                    sessionId = activeSessionId ?: "",
                    senderPeerId = localPeerId,
                    sentAt = System.currentTimeMillis(),
                    payloadJson = cancelAckJson
                )
                transport.sendBytes(endpointId, ProtocolCodec.serializeEnvelope(ackEnvelope))
            }
            MessageType.SESSION_STOP -> {
                coordinatorEndpointId = null
                _connectionState.value = ConnectionState.DISCONNECTED
                tempFileManager.purgeTemporaryFiles()
            }
            else -> {}
        }
    }

    private suspend fun handleTaskOffer(endpointId: String, offer: TaskOfferPayload) {
        if (_isWorkerPaused.value) {
            sendReject(endpointId, offer.taskId, offer.attemptId, ErrorCodes.WORKER_PAUSED)
            return
        }

        if (offer.inputSizeBytes > ProtocolLimits.MAX_INPUT_IMAGE_BYTES) {
            sendReject(endpointId, offer.taskId, offer.attemptId, ErrorCodes.PAYLOAD_TOO_LARGE)
            return
        }

        val executor = executorRegistry.get(offer.taskType)
        if (executor == null) {
            sendReject(endpointId, offer.taskId, offer.attemptId, ErrorCodes.UNSUPPORTED_TASK_TYPE)
            return
        }

        // Accept offer and register pending offer awaiting payload
        pendingOffers[offer.taskId] = offer

        val accept = TaskAcceptPayload(
            taskId = offer.taskId,
            attemptId = offer.attemptId
        )
        val envelope = Envelope(
            type = MessageType.TASK_ACCEPT,
            messageId = UUID.randomUUID().toString(),
            sessionId = activeSessionId ?: "",
            senderPeerId = localPeerId,
            sentAt = System.currentTimeMillis(),
            payloadJson = ProtocolCodec.encodePayload(accept)
        )
        transport.sendBytes(endpointId, ProtocolCodec.serializeEnvelope(envelope))
    }

    private suspend fun handleIncomingFilePayload(endpointId: String, file: File) {
        // Find matching pending offer by verifying SHA-256
        val fileHash = HashUtils.sha256(file)
        val matchingEntry = pendingOffers.entries.find { it.value.inputSha256.equals(fileHash, ignoreCase = true) }

        if (matchingEntry == null) {
            SafeLogger.w("WorkerEngine", "unexpected_payload", "hash=$fileHash")
            file.delete()
            return
        }

        val offer = matchingEntry.value
        pendingOffers.remove(offer.taskId)

        // Send TASK_START
        val startPayload = TaskStartPayload(
            taskId = offer.taskId,
            attemptId = offer.attemptId,
            startedAt = System.currentTimeMillis()
        )
        val startEnvelope = Envelope(
            type = MessageType.TASK_START,
            messageId = UUID.randomUUID().toString(),
            sessionId = activeSessionId ?: "",
            senderPeerId = localPeerId,
            sentAt = System.currentTimeMillis(),
            payloadJson = ProtocolCodec.encodePayload(startPayload)
        )
        transport.sendBytes(endpointId, ProtocolCodec.serializeEnvelope(startEnvelope))

        // Execute OCR using registered executor
        val executor = executorRegistry.get(offer.taskType) ?: return
        val result = executor.execute(
            taskId = offer.taskId,
            attemptId = offer.attemptId,
            inputFile = file,
            onProgress = { stage ->
                _currentProcessingStage.value = "Executing OCR ($stage)"
                sendProgress(endpointId, offer.taskId, offer.attemptId, stage)
            }
        )

        // Send TASK_RESULT
        when (result) {
            is ExecutorResult.Success -> {
                _completedTaskCount.value += 1
                _currentProcessingStage.value = "Completed task ${offer.taskId.take(8)}"
                val resPayload = TaskResultPayload(
                    taskId = offer.taskId,
                    attemptId = offer.attemptId,
                    success = true,
                    outputSha256 = result.outputSha256,
                    outputSizeBytes = result.outputSizeBytes,
                    processingDurationMs = result.durationMs,
                    executorVersion = result.executorVersion,
                    scriptUsed = result.scriptUsed.name,
                    text = result.text
                )
                val resEnvelope = Envelope(
                    type = MessageType.TASK_RESULT,
                    messageId = UUID.randomUUID().toString(),
                    sessionId = activeSessionId ?: "",
                    senderPeerId = localPeerId,
                    sentAt = System.currentTimeMillis(),
                    payloadJson = ProtocolCodec.encodePayload(resPayload)
                )
                transport.sendBytes(endpointId, ProtocolCodec.serializeEnvelope(resEnvelope))
            }
            is ExecutorResult.Failure -> {
                _currentProcessingStage.value = "Failed: ${result.errorCode}"
                val failPayload = TaskResultPayload(
                    taskId = offer.taskId,
                    attemptId = offer.attemptId,
                    success = false,
                    errorCode = result.errorCode,
                    errorMessage = result.errorMessage
                )
                val failEnvelope = Envelope(
                    type = MessageType.TASK_RESULT,
                    messageId = UUID.randomUUID().toString(),
                    sessionId = activeSessionId ?: "",
                    senderPeerId = localPeerId,
                    sentAt = System.currentTimeMillis(),
                    payloadJson = ProtocolCodec.encodePayload(failPayload)
                )
                transport.sendBytes(endpointId, ProtocolCodec.serializeEnvelope(failEnvelope))
            }
        }

        // Clean up received input file
        file.delete()
    }

    private suspend fun sendProgress(endpointId: String, taskId: String, attemptId: String, stage: String) {
        val progress = TaskProgressPayload(
            taskId = taskId,
            attemptId = attemptId,
            stage = stage,
            timestamp = System.currentTimeMillis()
        )
        val envelope = Envelope(
            type = MessageType.TASK_PROGRESS,
            messageId = UUID.randomUUID().toString(),
            sessionId = activeSessionId ?: "",
            senderPeerId = localPeerId,
            sentAt = System.currentTimeMillis(),
            payloadJson = ProtocolCodec.encodePayload(progress)
        )
        transport.sendBytes(endpointId, ProtocolCodec.serializeEnvelope(envelope))
    }

    private suspend fun sendReject(endpointId: String, taskId: String, attemptId: String, reason: String) {
        val reject = TaskRejectPayload(
            taskId = taskId,
            attemptId = attemptId,
            reasonCode = reason
        )
        val envelope = Envelope(
            type = MessageType.TASK_REJECT,
            messageId = UUID.randomUUID().toString(),
            sessionId = activeSessionId ?: "",
            senderPeerId = localPeerId,
            sentAt = System.currentTimeMillis(),
            payloadJson = ProtocolCodec.encodePayload(reject)
        )
        transport.sendBytes(endpointId, ProtocolCodec.serializeEnvelope(envelope))
    }

    fun disconnect() {
        scope.launch(Dispatchers.IO) {
            coordinatorEndpointId?.let { transport.disconnect(it) }
            coordinatorEndpointId = null
            _connectionState.value = ConnectionState.DISCONNECTED
            pendingOffers.clear()
            tempFileManager.purgeTemporaryFiles()
        }
    }
}
