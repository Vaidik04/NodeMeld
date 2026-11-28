package org.swarmos.presentation.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.swarmos.SwarmApplication
import org.swarmos.data.local.BenchmarkRunEntity
import org.swarmos.data.local.FederatedRoundEntity
import org.swarmos.data.local.ResultEntity
import org.swarmos.data.local.SessionEventEntity
import org.swarmos.data.local.SimulationRunEntity
import org.swarmos.data.local.TaskEntity
import org.swarmos.data.local.UserPreferences
import org.swarmos.data.local.WorkflowDefinitionEntity
import org.swarmos.data.local.WorkflowRunEntity
import org.swarmos.domain.simulator.SimulationParameters
import org.swarmos.domain.model.SimulationRun
import org.swarmos.domain.model.SwarmRole
import org.swarmos.domain.model.TaskState
import org.swarmos.domain.model.TaskTypes
import org.swarmos.domain.model.WorkflowDefinition
import org.swarmos.domain.workflow.WorkflowTemplates
import org.swarmos.security.HashUtils
import org.swarmos.service.SwarmSessionService
import org.swarmos.transport.TransportMode
import java.util.UUID

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = getApplication<SwarmApplication>()

    val preferences: StateFlow<UserPreferences> = app.preferencesRepository.preferencesFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            UserPreferences(
                alias = "Android Device",
                workerOptIn = false,
                maxInFlightTasks = 2,
                maxInputBytes = 15 * 1024 * 1024,
                maxWorkers = 4,
                keepOcrText = true,
                includeCoordinatorAsWorker = true,
                hasCompletedOnboarding = false,
                isDarkMode = null
            )
        )

    val isAirgapped: StateFlow<Boolean> = app.connectivityObserver.isAirgappedFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), app.connectivityObserver.isCurrentlyAirgapped())

    val activeTransportMode: StateFlow<TransportMode> = app.transport.activeMode

    init {
        viewModelScope.launch {
            preferences.collect { prefs ->
                val mode = try {
                    TransportMode.valueOf(prefs.transportMode)
                } catch (_: Exception) {
                    TransportMode.NEARBY_CLUSTER
                }
                app.transport.setTransportMode(mode)
            }
        }
    }

    fun completeOnboarding(alias: String) {
        viewModelScope.launch {
            app.preferencesRepository.setAlias(alias)
            app.preferencesRepository.setOnboardingCompleted(true)
        }
    }
}

class SwarmSessionViewModel(application: Application) : AndroidViewModel(application) {
    private val app = getApplication<SwarmApplication>()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val _currentRole = MutableStateFlow<SwarmRole?>(null)
    val currentRole: StateFlow<SwarmRole?> = _currentRole.asStateFlow()

    val coordinatorPeers = app.coordinatorEngine.connectedPeers
    val coordinatorAuthDigit = app.coordinatorEngine.pendingAuthDigit

    val workerState = app.workerEngine.connectionState
    val discoveredCoordinators = app.workerEngine.discoveredCoordinators
    val workerAuthDigit = app.workerEngine.pendingAuthDigit
    val isWorkerPaused = app.workerEngine.isWorkerPaused
    val workerCompletedTasks = app.workerEngine.completedTaskCount
    val workerStage = app.workerEngine.currentProcessingStage

    val sessionTasks: StateFlow<List<TaskEntity>> = _activeSessionId
        .flatMapLatest { id ->
            if (id != null) app.database.taskDao().getTasksForSession(id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sessionEvents: StateFlow<List<SessionEventEntity>> = _activeSessionId
        .flatMapLatest { id ->
            if (id != null) app.database.sessionEventDao().getEventsForSession(id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun startCoordinatorSession(alias: String, maxWorkers: Int, includeSelf: Boolean) {
        val sessionId = UUID.randomUUID().toString()
        _activeSessionId.value = sessionId
        _currentRole.value = SwarmRole.COORDINATOR
        SwarmSessionService.start(app)
        app.coordinatorEngine.startCoordinatorSession(
            sessionId = sessionId,
            alias = alias,
            maxWorkers = maxWorkers,
            includeSelfAsWorker = includeSelf
        )
    }

    fun startWorkerDiscovery(alias: String) {
        _currentRole.value = SwarmRole.WORKER
        app.workerEngine.startDiscovery(alias)
    }

    fun stopWorkerDiscovery() = app.workerEngine.stopDiscovery()
    fun connectToCoordinator(endpointId: String) = app.workerEngine.connectToCoordinator(endpointId)
    fun setWorkerPaused(paused: Boolean) = app.workerEngine.setPaused(paused)
    fun disconnectWorker() = app.workerEngine.disconnect()

    fun confirmAuthDigits(endpointId: String, accept: Boolean) {
        if (coordinatorAuthDigit.value != null) {
            app.coordinatorEngine.confirmAuthDigits(endpointId, accept)
        } else {
            app.workerEngine.confirmAuthDigits(endpointId, accept)
        }
    }

    fun dispatchBatch(uris: List<Uri>) {
        val sessionId = _activeSessionId.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val newTasks = mutableListOf<TaskEntity>()
            val now = System.currentTimeMillis()
            for (uri in uris) {
                try {
                    val localFile = app.tempFileManager.copyFromUri(uri, "batch")
                    val inputHash = HashUtils.sha256(localFile)
                    newTasks.add(
                        TaskEntity(
                            taskId = UUID.randomUUID().toString(),
                            sessionId = sessionId,
                            localInputPath = localFile.absolutePath,
                            inputSizeBytes = localFile.length(),
                            inputSha256 = inputHash,
                            taskType = TaskTypes.OCR_MLKIT,
                            state = TaskState.QUEUED.name,
                            assignedPeerId = null,
                            currentAttempt = 0,
                            currentAttemptId = null,
                            leaseDeadlineMs = 0L,
                            progressStage = "QUEUED",
                            failureCode = null,
                            resultSha256 = null,
                            resultText = null,
                            processingDurationMs = 0L,
                            createdAt = now,
                            updatedAt = now,
                            completedAt = null
                        )
                    )
                } catch (_: Exception) {
                }
            }
            if (newTasks.isNotEmpty()) {
                app.database.taskDao().insertTasks(newTasks)
            }
        }
    }

    fun cancelTask(taskId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            if (_currentRole.value == SwarmRole.COORDINATOR) {
                app.coordinatorEngine.cancelTask(taskId)
            } else {
                app.database.taskDao().cancelTask(taskId, System.currentTimeMillis())
            }
        }
    }

    fun stopCoordinatorSession() {
        viewModelScope.launch {
            app.coordinatorEngine.stopSession()
            SwarmSessionService.stop(app)
            _activeSessionId.value = null
            _currentRole.value = null
        }
    }
}

class ResultsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = getApplication<SwarmApplication>()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val allResults: StateFlow<List<ResultEntity>> = app.database.resultDao().getAllResults()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredResults: StateFlow<List<ResultEntity>> = combine(allResults, _searchQuery) { results, query ->
        if (query.isBlank()) results else results.filter { it.text.contains(query, ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun deleteResult(resultId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            app.database.resultDao().deleteResult(resultId)
        }
    }

    fun clearAllResults() {
        viewModelScope.launch(Dispatchers.IO) {
            app.database.resultDao().clearAllResults()
            app.database.taskDao().clearAllTasks()
            app.tempFileManager.purgeAllTaskFiles()
        }
    }
}

class ResearchLabViewModel(application: Application) : AndroidViewModel(application) {
    private val app = getApplication<SwarmApplication>()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    val benchmarks: StateFlow<List<BenchmarkRunEntity>> = app.database.benchmarkDao().getAllBenchmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val workflows: StateFlow<List<WorkflowDefinitionEntity>> = app.database.workflowDao().getAllDefinitions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val workflowRuns: StateFlow<List<WorkflowRunEntity>> = app.database.workflowDao().getAllRuns()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val simulations: StateFlow<List<SimulationRunEntity>> = app.database.simulationDao().getAllSimulations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val federatedRounds: StateFlow<List<FederatedRoundEntity>> = app.database.federatedDao().getAllRounds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun runBenchmark(peerCount: Int) {
        viewModelScope.launch {
            _snackbarMessages.tryEmit("Running on-device OCR benchmark...")
            try {
                val run = app.benchmarkRunner.runStandardBenchmark(peerCount = peerCount)
                _snackbarMessages.tryEmit("Benchmark complete: ${run.durationMs}ms (${run.throughputTasksPerSec} tasks/sec)")
            } catch (e: Exception) {
                _snackbarMessages.tryEmit("Benchmark failed: ${e.message}")
            }
        }
    }

    fun executeWorkflow(def: WorkflowDefinition, imageUri: Uri?) {
        viewModelScope.launch(Dispatchers.IO) {
            val inputFile = imageUri?.let {
                try {
                    app.tempFileManager.copyFromUri(it, "workflow")
                } catch (_: Exception) {
                    null
                }
            }
            val runId = app.workflowOrchestrator.startWorkflowRun(def)
            _snackbarMessages.tryEmit("Running pipeline: ${def.title}...")
            val finalRun = app.workflowOrchestrator.executeWorkflowRun(runId, def, inputFile)
            _snackbarMessages.tryEmit("Pipeline ${def.title}: ${finalRun.state}")
        }
    }

    fun saveCustomWorkflow(def: WorkflowDefinition) {
        viewModelScope.launch(Dispatchers.IO) {
            app.database.workflowDao().insertDefinition(WorkflowTemplates.toEntity(def))
            _snackbarMessages.tryEmit("Saved pipeline: ${def.title}")
        }
    }

    fun runSimulation(params: SimulationParameters): SimulationRun {
        val run = app.digitalTwinSimulator.runSimulation(params)
        viewModelScope.launch(Dispatchers.IO) {
            app.database.simulationDao().insertSimulation(app.digitalTwinSimulator.toEntity(run))
        }
        return run
    }

    fun runFederatedRound(clientCount: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val rounds = federatedRounds.value
            val nextRoundNum = (rounds.maxOfOrNull { it.roundNumber } ?: 0) + 1
            val currentWeights = rounds.firstOrNull()?.let {
                try {
                    Json.decodeFromString<List<Double>>(it.weightsJson)
                } catch (_: Exception) {
                    listOf(0.5, -0.2, 0.1, 0.8)
                }
            } ?: listOf(0.5, -0.2, 0.1, 0.8)

            val updates = (1..clientCount).map { i ->
                app.federatedEngine.generateSyntheticClientUpdate(
                    peerId = "Client-$i",
                    currentWeights = currentWeights,
                    seed = System.currentTimeMillis() + i
                )
            }
            val aggregatedRound = app.federatedEngine.aggregate(
                updates = updates,
                roundNumber = nextRoundNum,
                modelVersion = nextRoundNum
            )
            app.database.federatedDao().insertRound(app.federatedEngine.toEntity(aggregatedRound))
            _snackbarMessages.tryEmit("Federated round #$nextRoundNum complete (Loss: ${aggregatedRound.meanLoss})")
        }
    }
}

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = getApplication<SwarmApplication>()

    fun setAlias(alias: String) = viewModelScope.launch { app.preferencesRepository.setAlias(alias) }
    fun setWorkerOptIn(optIn: Boolean) = viewModelScope.launch { app.preferencesRepository.setWorkerOptIn(optIn) }
    fun setMaxInFlightTasks(count: Int) = viewModelScope.launch { app.preferencesRepository.setMaxInFlightTasks(count) }
    fun setKeepOcrText(keep: Boolean) = viewModelScope.launch { app.preferencesRepository.setKeepOcrText(keep) }

    fun setTransportMode(modeKey: String) {
        viewModelScope.launch {
            app.preferencesRepository.setTransportMode(modeKey)
            val mode = try {
                TransportMode.valueOf(modeKey)
            } catch (_: Exception) {
                TransportMode.NEARBY_CLUSTER
            }
            app.transport.setTransportMode(mode)
        }
    }

    fun clearAllData() {
        viewModelScope.launch(Dispatchers.IO) {
            app.database.resultDao().clearAllResults()
            app.database.taskDao().clearAllTasks()
            app.database.benchmarkDao().clearAllBenchmarks()
            app.database.workflowDao().clearAllRuns()
            app.database.simulationDao().clearAllSimulations()
            app.database.federatedDao().clearAllRounds()
            app.tempFileManager.purgeAllTaskFiles()
        }
    }
}
