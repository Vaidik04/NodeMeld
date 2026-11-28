package org.swarmos.coordinator

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.swarmos.data.local.PeerEntity
import org.swarmos.data.local.ResultEntity
import org.swarmos.data.local.SessionEntity
import org.swarmos.data.local.SessionEventEntity
import org.swarmos.data.local.SwarmDatabase
import org.swarmos.data.local.TaskEntity
import org.swarmos.domain.consensus.ConsensusVerificationEngine
import org.swarmos.domain.model.ConnectionState
import org.swarmos.domain.model.OcrScript
import org.swarmos.domain.model.Peer
import org.swarmos.domain.model.SessionState
import org.swarmos.domain.model.SwarmRole
import org.swarmos.domain.model.Task
import org.swarmos.domain.model.TaskState
import org.swarmos.domain.scheduler.HardwareTelemetryCollector
import org.swarmos.domain.scheduler.SchedulerPolicy
import org.swarmos.domain.statemachine.TaskStateMachine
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
import org.swarmos.protocol.TaskOfferPayload
import org.swarmos.protocol.TaskResultPayload
import org.swarmos.security.HashUtils
import org.swarmos.security.SafeLogger
import org.swarmos.security.TempFileManager
import org.swarmos.transport.NearbyTransport
import org.swarmos.transport.TransportEvent
import java.io.File
import java.util.UUID

class CoordinatorEngine(
    private val context: Context,
    private val database: SwarmDatabase,
    private val transport: NearbyTransport,
    private val tempFileManager: TempFileManager,
    private val executorRegistry: ExecutorRegistry,
    private val scope: CoroutineScope
) {
    private val stateMachine = TaskStateMachine()
    private val scheduler = SchedulerPolicy()
    private val telemetryCollector = HardwareTelemetryCollector(context)
    private val consensusEngine = ConsensusVerificationEngine(consensusRequired = false)

    private var activeSessionId: String? = null
    private var localPeerId: String = UUID.randomUUID().toString()
    private var localAlias: String = "Coordinator"
    private var includeCoordinatorAsWorker: Boolean = true
    private var rotationCursor: Int = 0

    private val _connectedPeers = MutableStateFlow<Map<String, Peer>>(emptyMap())
    val connectedPeers: StateFlow<Map<String, Peer>> = _connectedPeers.asStateFlow()

    private var eventConsumerJob: Job? = null
    private var schedulerLoopJob: Job? = null
    private var leaseWatcherJob: Job? = null

    // Track pending auth digits for user confirmation: endpointId -> authDigits
    private val _pendingAuthDigit = MutableStateFlow<Pair<String, String>?>(null)
    val pendingAuthDigit: StateFlow<Pair<String, String>?> = _pendingAuthDigit.asStateFlow()

    fun startCoordinatorSession(
        sessionId: String,
        alias: String,
        maxWorkers: Int,
        includeSelfAsWorker: Boolean
    ) {
        activeSessionId = sessionId
        localPeerId = UUID.randomUUID().toString()
        localAlias = alias
        includeCoordinatorAsWorker = includeSelfAsWorker
        rotationCursor = 0

        scope.launch(Dispatchers.IO) {
            database.sessionDao().insertSession(
                SessionEntity(
                    sessionId = sessionId,
                    role = SwarmRole.COORDINATOR.name,
                    state = SessionState.ACTIVE.name,
                    protocolVersion = ProtocolLimits.PROTOCOL_VERSION,
                    maxWorkers = maxWorkers,
                    includeCoordinatorAsWorker = includeSelfAsWorker,
                    createdAt = System.currentTimeMillis(),
                    stoppedAt = null
                )
            )
            logEvent("SESSION_START", "Coordinator session started ($alias)")

            // Start serialized transport event loop
            startEventConsumer()

            // Start advertising
            transport.startAdvertising(localAlias, SwarmRole.COORDINATOR)

            // Start scheduler and lease watcher loops
            startSchedulerLoop()
            startLeaseWatcherLoop()
        }
    }

    private fun startEventConsumer() {
        eventConsumerJob?.cancel()
        eventConsumerJob = scope.launch(Dispatchers.IO) {
            transport.events.collect { event ->
                try {
                    handleTransportEvent(event)
                } catch (e: Exception) {
                    SafeLogger.w("CoordinatorEngine", "event_handle_error: ${e.message}")
                }
            }
        }
    }

    private suspend fun handleTransportEvent(event: TransportEvent) {
        when (event) {
            is TransportEvent.ConnectionInitiated -> {
                logEvent("AUTH_DIGITS_SHOWN", "Received pairing code from ${event.endpointName}")
                _pendingAuthDigit.value = Pair(event.endpointId, event.authDigits)
            }
            is TransportEvent.ConnectionResult -> {
                _pendingAuthDigit.value = null
                if (event.statusCode == 0) { // SUCCESS
                    logEvent("PEER_CONNECTED", "Peer connection succeeded (${event.endpointId})")
                    sendHello(event.endpointId)
                } else {
                    logEvent("PEER_CONNECT_FAILED", "Connection failed with code ${event.statusCode}")
                }
            }
            is TransportEvent.Disconnected -> {
                handlePeerDisconnected(event.endpointId)
            }
            is TransportEvent.PayloadReceived -> {
                if (event.bytes != null) {
                    handleIncomingControlEnvelope(event.endpointId, event.bytes)
                }
            }
            is TransportEvent.PayloadTransferStatus -> {
                // Track transfer progress
            }
            else -> {}
        }
    }

    fun confirmAuthDigits(endpointId: String, accept: Boolean) {
        _pendingAuthDigit.value = null
        scope.launch(Dispatchers.IO) {
            if (accept) {
                transport.acceptConnection(endpointId)
            } else {
                transport.rejectConnection(endpointId)
            }
        }
    }

    private suspend fun sendHello(endpointId: String) {
        val hello = HelloPayload(
            alias = localAlias,
            appVersion = "1.0.0",
            appVersionCode = 1,
            role = SwarmRole.COORDINATOR.name
        )
        val envelope = Envelope(
            type = MessageType.HELLO,
            messageId = UUID.randomUUID().toString(),
            protocolVersion = ProtocolLimits.PROTOCOL_VERSION,
            sessionId = activeSessionId ?: return,
            senderPeerId = localPeerId,
            sentAt = System.currentTimeMillis(),
            payloadJson = ProtocolCodec.encodePayload(hello)
        )
        transport.sendBytes(endpointId, ProtocolCodec.serializeEnvelope(envelope))
    }

    private suspend fun handleIncomingControlEnvelope(endpointId: String, bytes: ByteArray) {
        val envelope = try {
            ProtocolCodec.deserializeEnvelope(bytes)
        } catch (e: Exception) {
            SafeLogger.w("CoordinatorEngine", "malformed_envelope: ${e.message}")
            return
        }

        // Allow HELLO messages through even if the worker used a placeholder session ID,
        // since the session ID is assigned by the coordinator and the worker learns it
        // from the first TASK_OFFER it receives. All other message types must match.
        val isHelloWithPendingSession = envelope.type == MessageType.HELLO &&
            (envelope.sessionId == "PENDING_SESSION_HANDSHAKE" || envelope.sessionId != activeSessionId)
        if (!isHelloWithPendingSession && envelope.sessionId != activeSessionId) {
            SafeLogger.w("CoordinatorEngine", "session_mismatch (${envelope.sessionId} != $activeSessionId)")
            return
        }

        when (envelope.type) {
            MessageType.HELLO -> {
                val hello = ProtocolCodec.decodePayload<HelloPayload>(envelope.payloadJson)
                val peer = Peer(
                    peerId = envelope.senderPeerId,
                    endpointId = endpointId,
                    alias = hello.alias,
                    role = SwarmRole.WORKER,
                    connectionState = ConnectionState.CONNECTED,
                    appVersion = hello.appVersion,
                    protocolVersion = envelope.protocolVersion
                )
                updatePeer(peer)
                logEvent("PEER_AUTHENTICATED", "Worker ${hello.alias} ready")
            }
            MessageType.CAPABILITIES -> {
                val caps = ProtocolCodec.decodePayload<CapabilitiesPayload>(envelope.payloadJson)
                val existing = _connectedPeers.value[envelope.senderPeerId] ?: return
                val updated = existing.copy(
                    supportedTaskTypes = caps.supportedTaskTypes,
                    supportedScripts = caps.supportedOcrScripts.map {
                        try { OcrScript.valueOf(it) } catch (e: Exception) { OcrScript.UNKNOWN }
                    },
                    maxInFlightTasks = caps.maxInFlightTasks,
                    maxInputBytes = caps.maxInputBytes,
                    isAvailable = caps.isAvailable
                )
                updatePeer(updated)
                logEvent("CAPABILITIES_RECEIVED", "Capabilities updated for ${existing.alias}")
            }
            MessageType.TASK_ACCEPT -> {
                val accept = ProtocolCodec.decodePayload<org.swarmos.protocol.TaskAcceptPayload>(envelope.payloadJson)
                handleTaskAcceptedByWorker(accept.taskId, accept.attemptId, endpointId)
            }
            MessageType.TASK_REJECT -> {
                val reject = ProtocolCodec.decodePayload<org.swarmos.protocol.TaskRejectPayload>(envelope.payloadJson)
                handleTaskRejectedByWorker(reject.taskId, reject.attemptId, reject.reasonCode)
            }
            MessageType.TASK_START -> {
                val start = ProtocolCodec.decodePayload<org.swarmos.protocol.TaskStartPayload>(envelope.payloadJson)
                handleTaskStartedByWorker(start.taskId, start.attemptId)
            }
            MessageType.TASK_PROGRESS -> {
                val progress = ProtocolCodec.decodePayload<org.swarmos.protocol.TaskProgressPayload>(envelope.payloadJson)
                handleTaskProgress(progress.taskId, progress.attemptId, progress.stage)
            }
            MessageType.TASK_RESULT -> {
                val result = ProtocolCodec.decodePayload<TaskResultPayload>(envelope.payloadJson)
                handleTaskResult(endpointId, envelope.senderPeerId, result)
            }
            MessageType.CANCEL_ACK -> {
                val ack = ProtocolCodec.decodePayload<org.swarmos.protocol.CancelAckPayload>(envelope.payloadJson)
                SafeLogger.i("CoordinatorEngine", "cancel_ack_received", "taskId=${ack.taskId.take(8)}")
            }
            else -> {}
        }
    }

    private suspend fun updatePeer(peer: Peer) {
        val current = _connectedPeers.value.toMutableMap()
        current[peer.peerId] = peer
        _connectedPeers.value = current

        database.peerDao().insertOrUpdatePeer(
            PeerEntity(
                peerId = peer.peerId,
                sessionId = activeSessionId ?: "",
                alias = peer.alias,
                connectionState = peer.connectionState.name,
                capabilitiesJson = ProtocolCodec.encodePayload(peer.supportedTaskTypes),
                appVersion = peer.appVersion,
                protocolVersion = peer.protocolVersion,
                connectedAt = System.currentTimeMillis(),
                disconnectedAt = null,
                lastSafeErrorCode = null
            )
        )
    }

    private suspend fun handlePeerDisconnected(endpointId: String) {
        val peerEntry = _connectedPeers.value.entries.find { it.value.endpointId == endpointId }
        if (peerEntry != null) {
            val peer = peerEntry.value
            val current = _connectedPeers.value.toMutableMap()
            current.remove(peer.peerId)
            _connectedPeers.value = current

            logEvent("PEER_DISCONNECTED", "Worker ${peer.alias} disconnected")

            // Requeue tasks assigned to this peer that were unfinished
            val sessionId = activeSessionId ?: return
            val activeTasks = database.taskDao().getActiveTasks(sessionId)
            for (taskEntity in activeTasks) {
                if (taskEntity.assignedPeerId == peer.peerId) {
                    val domainTask = taskEntityToDomain(taskEntity)
                    val result = stateMachine.handleFailureOrTimeout(
                        domainTask,
                        ErrorCodes.LEASE_EXPIRED,
                        isRetryable = true
                    )
                    if (result is TaskStateMachine.TransitionResult.Success) {
                        database.taskDao().updateTask(domainToTaskEntity(result.updatedTask))
                        logEvent("TASK_REQUEUED", "Task ${taskEntity.taskId.take(8)} requeued due to peer disconnect")
                    }
                }
            }
        }
    }

    private fun startSchedulerLoop() {
        schedulerLoopJob?.cancel()
        schedulerLoopJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val sessionId = activeSessionId ?: break
                try {
                    val queuedTasks = database.taskDao().getTasksByState(sessionId, TaskState.QUEUED.name)

                    for (taskEntity in queuedTasks) {
                        val domainTask = taskEntityToDomain(taskEntity)
                        val candidates = _connectedPeers.value.values.toList()

                        val decision = scheduler.selectWorker(candidates, domainTask, rotationCursor)
                        if (decision != null && decision.selectedPeer != null && !decision.preferLocal) {
                            rotationCursor = decision.updatedCursor
                            dispatchTaskOffer(domainTask, decision.selectedPeer, decision.rationale)
                        } else if (includeCoordinatorAsWorker) {
                            val localHealth = telemetryCollector.evaluateCurrentHealth(1)
                            if (!localHealth.shouldPause) {
                                executeTaskLocally(domainTask)
                            }
                        }
                    }
                } catch (e: Exception) {
                    SafeLogger.w("CoordinatorEngine", "scheduler_loop_error: ${e.message}")
                }
                delay(1000)
            }
        }
    }

    private suspend fun dispatchTaskOffer(task: Task, worker: Peer, rationale: String) {
        val transition = stateMachine.offerToPeer(task, worker.peerId)
        if (transition !is TaskStateMachine.TransitionResult.Success) return

        val updatedTask = transition.updatedTask
        database.taskDao().updateTask(domainToTaskEntity(updatedTask))

        logEvent("TASK_OFFERED", "Offered ${task.taskId.take(8)} to ${worker.alias} ($rationale)")

        val offer = TaskOfferPayload(
            taskId = updatedTask.taskId,
            attemptId = updatedTask.currentAttemptId ?: "",
            taskType = updatedTask.taskType,
            inputSizeBytes = updatedTask.inputSizeBytes,
            inputSha256 = updatedTask.inputSha256,
            leaseDeadlineMs = updatedTask.leaseDeadlineMs
        )
        val envelope = Envelope(
            type = MessageType.TASK_OFFER,
            messageId = UUID.randomUUID().toString(),
            sessionId = activeSessionId ?: "",
            senderPeerId = localPeerId,
            sentAt = System.currentTimeMillis(),
            payloadJson = ProtocolCodec.encodePayload(offer)
        )
        transport.sendBytes(worker.endpointId, ProtocolCodec.serializeEnvelope(envelope))

        // Record attempt
        val now = System.currentTimeMillis()
        database.attemptDao().insertAttempt(
            org.swarmos.data.local.AttemptEntity(
                attemptId = updatedTask.currentAttemptId ?: UUID.randomUUID().toString(),
                taskId = updatedTask.taskId,
                sessionId = activeSessionId ?: "",
                peerId = worker.peerId,
                attemptNumber = updatedTask.currentAttempt,
                state = "OFFERED",
                offeredAtMs = now,
                acceptedAtMs = null,
                startedAtMs = null,
                completedAtMs = null,
                leaseDeadlineMs = updatedTask.leaseDeadlineMs,
                transferBytes = updatedTask.inputSizeBytes,
                executionDurationMs = 0L,
                failureCode = null
            )
        )
    }

    private suspend fun handleTaskAcceptedByWorker(taskId: String, attemptId: String, endpointId: String) {
        val taskEntity = database.taskDao().getTaskById(taskId) ?: return
        val domainTask = taskEntityToDomain(taskEntity)

        val transition = stateMachine.onAccepted(domainTask, attemptId)
        if (transition is TaskStateMachine.TransitionResult.Success) {
            database.taskDao().updateTask(domainToTaskEntity(transition.updatedTask))
            logEvent("TASK_ACCEPTED", "Worker accepted task ${taskId.take(8)}; transmitting image")

            // Send actual image payload file to worker
            val inputFile = File(domainTask.localInputPath)
            if (inputFile.exists()) {
                transport.sendFile(endpointId, inputFile)
            } else {
                stateMachine.handleFailureOrTimeout(domainTask, ErrorCodes.INPUT_INVALID, false)
            }
        }
    }

    private suspend fun handleTaskRejectedByWorker(taskId: String, attemptId: String, reason: String) {
        val taskEntity = database.taskDao().getTaskById(taskId) ?: return
        val domainTask = taskEntityToDomain(taskEntity)

        val isRetryable = ErrorCodes.isRetryable(reason)
        val transition = stateMachine.handleFailureOrTimeout(domainTask, reason, isRetryable)
        if (transition is TaskStateMachine.TransitionResult.Success) {
            database.taskDao().updateTask(domainToTaskEntity(transition.updatedTask))
            logEvent("TASK_REJECTED", "Worker rejected task ${taskId.take(8)} ($reason)")
        }
    }

    private suspend fun handleTaskStartedByWorker(taskId: String, attemptId: String) {
        val taskEntity = database.taskDao().getTaskById(taskId) ?: return
        val domainTask = taskEntityToDomain(taskEntity)

        val transition = stateMachine.onStarted(domainTask, attemptId)
        if (transition is TaskStateMachine.TransitionResult.Success) {
            database.taskDao().updateTask(domainToTaskEntity(transition.updatedTask))
            logEvent("TASK_RUNNING", "Worker started execution on ${taskId.take(8)}")
        }
    }

    private suspend fun handleTaskProgress(taskId: String, attemptId: String, stage: String) {
        val taskEntity = database.taskDao().getTaskById(taskId) ?: return
        val domainTask = taskEntityToDomain(taskEntity)

        val transition = stateMachine.onProgress(domainTask, attemptId, stage)
        if (transition is TaskStateMachine.TransitionResult.Success) {
            database.taskDao().updateTask(domainToTaskEntity(transition.updatedTask))
        }
    }

    private suspend fun handleTaskResult(endpointId: String, peerId: String, result: TaskResultPayload) {
        val taskEntity = database.taskDao().getTaskById(result.taskId) ?: return
        val domainTask = taskEntityToDomain(taskEntity)

        if (domainTask.state.isTerminal) {
            // Already completed or cancelled - reject duplicate safely
            sendResultAck(endpointId, result.taskId, result.attemptId, accepted = false, rejectionCode = ErrorCodes.DUPLICATE_RESULT)
            return
        }

        if (result.success && result.outputSha256 != null) {
            // Verify output hash
            val textBytes = result.text.toByteArray(Charsets.UTF_8)
            val computedHash = HashUtils.sha256(textBytes)
            if (computedHash != result.outputSha256) {
                // Hash mismatch - retryable failure
                val transition = stateMachine.handleFailureOrTimeout(domainTask, ErrorCodes.PAYLOAD_HASH_MISMATCH, isRetryable = true)
                if (transition is TaskStateMachine.TransitionResult.Success) {
                    database.taskDao().updateTask(domainToTaskEntity(transition.updatedTask))
                }
                sendResultAck(endpointId, result.taskId, result.attemptId, accepted = false, rejectionCode = ErrorCodes.PAYLOAD_HASH_MISMATCH)
                return
            }

            val consensusOutcome = consensusEngine.submitResult(
                org.swarmos.domain.consensus.TaskResultSubmission(
                    taskId = result.taskId,
                    peerId = peerId,
                    outputSha256 = result.outputSha256,
                    outputText = result.text,
                    durationMs = result.processingDurationMs
                )
            )
            val resolvedVerificationLevel = when (consensusOutcome) {
                is org.swarmos.domain.consensus.ConsensusOutcome.VerifiedMatch -> consensusOutcome.verificationLevel
                else -> org.swarmos.domain.model.VerificationLevel.TRANSFER_VALIDATED.name
            }

            val transition = stateMachine.onSucceeded(
                domainTask,
                result.attemptId,
                result.outputSha256,
                result.text,
                result.processingDurationMs
            )

            if (transition is TaskStateMachine.TransitionResult.Success) {
                val updatedTaskEntity = domainToTaskEntity(transition.updatedTask)
                val resultEntity = ResultEntity(
                    resultId = UUID.randomUUID().toString(),
                    taskId = result.taskId,
                    attemptId = result.attemptId,
                    executorVersion = result.executorVersion,
                    scriptUsed = result.scriptUsed,
                    text = result.text,
                    inputSha256 = domainTask.inputSha256,
                    outputSha256 = result.outputSha256,
                    outputSizeBytes = result.outputSizeBytes,
                    processingDurationMs = result.processingDurationMs,
                    sourcePeerId = peerId,
                    verificationLevel = resolvedVerificationLevel,
                    acceptedAt = System.currentTimeMillis()
                )

                // Atomic transaction commit
                database.commitAcceptedResult(resultEntity, updatedTaskEntity)
                logEvent("TASK_SUCCEEDED", "Task ${result.taskId.take(8)} accepted and durably stored")
                sendResultAck(endpointId, result.taskId, result.attemptId, accepted = true, rejectionCode = null)
            }
        } else {
            // Worker reported failure
            val errorCode = result.errorCode ?: ErrorCodes.OCR_FAILED
            val isRetryable = ErrorCodes.isRetryable(errorCode)
            val transition = stateMachine.handleFailureOrTimeout(domainTask, errorCode, isRetryable)
            if (transition is TaskStateMachine.TransitionResult.Success) {
                database.taskDao().updateTask(domainToTaskEntity(transition.updatedTask))
                logEvent("TASK_FAILED", "Task ${result.taskId.take(8)} failed ($errorCode)")
            }
            sendResultAck(endpointId, result.taskId, result.attemptId, accepted = false, rejectionCode = errorCode)
        }
    }

    private suspend fun sendResultAck(
        endpointId: String,
        taskId: String,
        attemptId: String,
        accepted: Boolean,
        rejectionCode: String?
    ) {
        val ack = ResultAckPayload(
            taskId = taskId,
            attemptId = attemptId,
            accepted = accepted,
            rejectionCode = rejectionCode
        )
        val envelope = Envelope(
            type = MessageType.RESULT_ACK,
            messageId = UUID.randomUUID().toString(),
            sessionId = activeSessionId ?: "",
            senderPeerId = localPeerId,
            sentAt = System.currentTimeMillis(),
            payloadJson = ProtocolCodec.encodePayload(ack)
        )
        transport.sendBytes(endpointId, ProtocolCodec.serializeEnvelope(envelope))
    }

    private suspend fun executeTaskLocally(task: Task) {
        val attemptTransition = stateMachine.offerToPeer(task, "LOCAL_COORDINATOR")
        if (attemptTransition !is TaskStateMachine.TransitionResult.Success) return

        val offeredTask = attemptTransition.updatedTask
        val startedTransition = stateMachine.onStarted(offeredTask, offeredTask.currentAttemptId ?: "")
        if (startedTransition !is TaskStateMachine.TransitionResult.Success) return

        val runningTask = startedTransition.updatedTask
        database.taskDao().updateTask(domainToTaskEntity(runningTask))

        logEvent("LOCAL_EXECUTION", "Running OCR locally for ${task.taskId.take(8)}")

        val executor = executorRegistry.get(task.taskType)
        if (executor == null) {
            val fail = stateMachine.handleFailureOrTimeout(runningTask, ErrorCodes.UNSUPPORTED_TASK_TYPE, false)
            if (fail is TaskStateMachine.TransitionResult.Success) {
                database.taskDao().updateTask(domainToTaskEntity(fail.updatedTask))
            }
            return
        }

        val result = executor.execute(
            taskId = task.taskId,
            attemptId = runningTask.currentAttemptId ?: "",
            inputFile = File(task.localInputPath),
            onProgress = { stage ->
                val prog = stateMachine.onProgress(runningTask, runningTask.currentAttemptId ?: "", stage)
                if (prog is TaskStateMachine.TransitionResult.Success) {
                    database.taskDao().updateTask(domainToTaskEntity(prog.updatedTask))
                }
            }
        )

        when (result) {
            is ExecutorResult.Success -> {
                val success = stateMachine.onSucceeded(
                    runningTask,
                    result.attemptId,
                    result.outputSha256,
                    result.text,
                    result.durationMs
                )
                if (success is TaskStateMachine.TransitionResult.Success) {
                    val updatedEntity = domainToTaskEntity(success.updatedTask)
                    val resultEntity = ResultEntity(
                        resultId = UUID.randomUUID().toString(),
                        taskId = result.taskId,
                        attemptId = result.attemptId,
                        executorVersion = result.executorVersion,
                        scriptUsed = result.scriptUsed.name,
                        text = result.text,
                        inputSha256 = task.inputSha256,
                        outputSha256 = result.outputSha256,
                        outputSizeBytes = result.outputSizeBytes,
                        processingDurationMs = result.durationMs,
                        sourcePeerId = "LOCAL_COORDINATOR",
                        verificationLevel = org.swarmos.domain.model.VerificationLevel.SCHEMA_VALIDATED.name,
                        acceptedAt = System.currentTimeMillis()
                    )
                    database.commitAcceptedResult(resultEntity, updatedEntity)
                    logEvent("TASK_SUCCEEDED", "Local task ${task.taskId.take(8)} succeeded")
                }
            }
            is ExecutorResult.Failure -> {
                val fail = stateMachine.handleFailureOrTimeout(runningTask, result.errorCode, result.isRetryable)
                if (fail is TaskStateMachine.TransitionResult.Success) {
                    database.taskDao().updateTask(domainToTaskEntity(fail.updatedTask))
                    logEvent("TASK_FAILED", "Local task ${task.taskId.take(8)} failed (${result.errorCode})")
                }
            }
        }
    }

    private fun startLeaseWatcherLoop() {
        leaseWatcherJob?.cancel()
        leaseWatcherJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val sessionId = activeSessionId ?: break
                val now = System.currentTimeMillis()
                val activeTasks = database.taskDao().getActiveTasks(sessionId)

                for (taskEntity in activeTasks) {
                    // Check if lease deadline expired
                    if (taskEntity.leaseDeadlineMs > 0 && now > taskEntity.leaseDeadlineMs) {
                        val domainTask = taskEntityToDomain(taskEntity)
                        val transition = stateMachine.handleFailureOrTimeout(
                            domainTask,
                            ErrorCodes.LEASE_EXPIRED,
                            isRetryable = true
                        )
                        if (transition is TaskStateMachine.TransitionResult.Success) {
                            database.taskDao().updateTask(domainToTaskEntity(transition.updatedTask))
                            logEvent("LEASE_EXPIRED", "Task ${taskEntity.taskId.take(8)} lease expired; requeued")
                        }
                    }
                }
                delay(5000)
            }
        }
    }

    /**
     * Requests cancellation of a specific task. If the task is assigned to a remote worker,
     * sends a TASK_CANCEL message. Falls through to the state machine regardless.
     */
    suspend fun cancelTask(taskId: String) {
        val taskEntity = database.taskDao().getTaskById(taskId) ?: return
        val domainTask = taskEntityToDomain(taskEntity)

        // Notify assigned remote worker if task is in-flight
        if (domainTask.state.isActive && domainTask.assignedPeerId != null) {
            val worker = _connectedPeers.value[domainTask.assignedPeerId]
            if (worker != null) {
                val cancelPayload = org.swarmos.protocol.TaskCancelPayload(
                    taskId = taskId,
                    attemptId = domainTask.currentAttemptId ?: "",
                    reason = ErrorCodes.CANCELED
                )
                val envelope = Envelope(
                    type = MessageType.TASK_CANCEL,
                    messageId = java.util.UUID.randomUUID().toString(),
                    sessionId = activeSessionId ?: "",
                    senderPeerId = localPeerId,
                    sentAt = System.currentTimeMillis(),
                    payloadJson = ProtocolCodec.encodePayload(cancelPayload)
                )
                transport.sendBytes(worker.endpointId, ProtocolCodec.serializeEnvelope(envelope))
                logEvent("TASK_CANCEL_SENT", "Cancel sent to ${worker.alias} for ${taskId.take(8)}")
            }
        }

        val transition = stateMachine.confirmCancel(domainTask)
        if (transition is TaskStateMachine.TransitionResult.Success) {
            database.taskDao().updateTask(domainToTaskEntity(transition.updatedTask))
            logEvent("TASK_CANCELED", "Task ${taskId.take(8)} canceled")
        }
    }

    suspend fun stopSession() {
        val sessionId = activeSessionId ?: return
        database.sessionDao().stopSession(sessionId, System.currentTimeMillis())
        logEvent("SESSION_STOP", "Coordinator stopped session")

        schedulerLoopJob?.cancel()
        leaseWatcherJob?.cancel()
        eventConsumerJob?.cancel()

        transport.stopAdvertising()
        transport.stopAllEndpoints()
        _connectedPeers.value = emptyMap()
        activeSessionId = null
    }

    private suspend fun logEvent(eventType: String, message: String) {
        SafeLogger.i("CoordinatorEngine", eventType, message)
        val sessionId = activeSessionId ?: return
        database.sessionEventDao().insertEvent(
            SessionEventEntity(
                sessionId = sessionId,
                eventType = eventType,
                taskId = null,
                peerId = null,
                safeCode = null,
                message = message,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    private fun taskEntityToDomain(e: TaskEntity): Task = Task(
        taskId = e.taskId,
        sessionId = e.sessionId,
        localInputPath = e.localInputPath,
        inputSizeBytes = e.inputSizeBytes,
        inputSha256 = e.inputSha256,
        taskType = e.taskType,
        state = try { TaskState.valueOf(e.state) } catch (ex: Exception) { TaskState.QUEUED },
        assignedPeerId = e.assignedPeerId,
        currentAttempt = e.currentAttempt,
        currentAttemptId = e.currentAttemptId,
        leaseDeadlineMs = e.leaseDeadlineMs,
        progressStage = e.progressStage,
        failureCode = e.failureCode,
        resultSha256 = e.resultSha256,
        resultText = e.resultText,
        processingDurationMs = e.processingDurationMs,
        createdAt = e.createdAt,
        updatedAt = e.updatedAt,
        completedAt = e.completedAt
    )

    private fun domainToTaskEntity(d: Task): TaskEntity = TaskEntity(
        taskId = d.taskId,
        sessionId = d.sessionId,
        localInputPath = d.localInputPath,
        inputSizeBytes = d.inputSizeBytes,
        inputSha256 = d.inputSha256,
        taskType = d.taskType,
        state = d.state.name,
        assignedPeerId = d.assignedPeerId,
        currentAttempt = d.currentAttempt,
        currentAttemptId = d.currentAttemptId,
        leaseDeadlineMs = d.leaseDeadlineMs,
        progressStage = d.progressStage,
        failureCode = d.failureCode,
        resultSha256 = d.resultSha256,
        resultText = d.resultText,
        processingDurationMs = d.processingDurationMs,
        createdAt = d.createdAt,
        updatedAt = d.updatedAt,
        completedAt = d.completedAt
    )
}
