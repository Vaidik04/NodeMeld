package org.swarmos.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.swarmos.SwarmApplication
import org.swarmos.data.export.ExportUtils
import org.swarmos.data.local.SessionEventEntity
import org.swarmos.data.local.TaskEntity
import org.swarmos.data.local.UserPreferences
import org.swarmos.domain.model.SwarmRole
import org.swarmos.domain.model.TaskState
import org.swarmos.presentation.screens.BatchCreationScreen
import org.swarmos.presentation.screens.BenchmarkScreen
import org.swarmos.presentation.screens.ClusterTopologyScreen
import org.swarmos.presentation.screens.CreateSessionScreen
import org.swarmos.presentation.screens.HomeScreen
import org.swarmos.presentation.screens.JoinDiscoverScreen
import org.swarmos.presentation.screens.LiveSwarmRoomScreen
import org.swarmos.presentation.screens.OnboardingScreen
import org.swarmos.presentation.screens.ResultsScreen
import org.swarmos.presentation.screens.SettingsScreen
import org.swarmos.presentation.screens.TaskQueueScreen
import org.swarmos.presentation.theme.SwarmOSTheme
import org.swarmos.security.HashUtils
import org.swarmos.service.SwarmSessionService
import java.util.UUID

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as SwarmApplication

        setContent {
            val preferences by app.preferencesRepository.preferencesFlow.collectAsState(
                initial = UserPreferences(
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

            SwarmOSTheme(darkTheme = preferences.isDarkMode ?: androidx.compose.foundation.isSystemInDarkTheme()) {
                SwarmAppContent(app = app, preferences = preferences)
            }
        }
    }
}

@Composable
fun SwarmAppContent(app: SwarmApplication, preferences: UserPreferences) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Observe Engines
    val coordinatorPeers by app.coordinatorEngine.connectedPeers.collectAsState()
    val coordinatorAuthDigit by app.coordinatorEngine.pendingAuthDigit.collectAsState()

    val workerState by app.workerEngine.connectionState.collectAsState()
    val discoveredCoordinators by app.workerEngine.discoveredCoordinators.collectAsState()
    val workerAuthDigit by app.workerEngine.pendingAuthDigit.collectAsState()
    val isWorkerPaused by app.workerEngine.isWorkerPaused.collectAsState()
    val workerCompletedTasks by app.workerEngine.completedTaskCount.collectAsState()
    val workerStage by app.workerEngine.currentProcessingStage.collectAsState()

    // Observe Database
    val allResults by app.database.resultDao().getAllResults().collectAsState(initial = emptyList())
    val allBenchmarks by app.database.benchmarkDao().getAllBenchmarks().collectAsState(initial = emptyList())
    val allWorkflows by app.database.workflowDao().getAllDefinitions().collectAsState(initial = emptyList())
    val allWorkflowRuns by app.database.workflowDao().getAllRuns().collectAsState(initial = emptyList())
    val allSimulations by app.database.simulationDao().getAllSimulations().collectAsState(initial = emptyList())
    val allFederatedRounds by app.database.federatedDao().getAllRounds().collectAsState(initial = emptyList())

    var activeSessionId by remember { mutableStateOf<String?>(null) }
    var currentRole by remember { mutableStateOf<SwarmRole?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    val filteredResults = if (searchQuery.isBlank()) {
        allResults
    } else {
        allResults.filter { it.text.contains(searchQuery, ignoreCase = true) }
    }

    val sessionTasks by if (activeSessionId != null) {
        app.database.taskDao().getTasksForSession(activeSessionId!!).collectAsState(initial = emptyList())
    } else {
        remember { mutableStateOf<List<TaskEntity>>(emptyList()) }
    }

    val sessionEvents by if (activeSessionId != null) {
        app.database.sessionEventDao().getEventsForSession(activeSessionId!!).collectAsState(initial = emptyList())
    } else {
        remember { mutableStateOf<List<SessionEventEntity>>(emptyList()) }
    }

    // Connectivity Permissions (Essential for P2P Cluster)
    val nearbyConnectivityPermissions = remember {
        val list = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            list.add(Manifest.permission.BLUETOOTH_SCAN)
            list.add(Manifest.permission.BLUETOOTH_ADVERTISE)
            list.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.NEARBY_WIFI_DEVICES)
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            list.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        list.toTypedArray()
    }

    var hasNearbyPermissions by remember {
        mutableStateOf(
            nearbyConnectivityPermissions.all { perm ->
                // Notifications are optional and should not block connectivity
                if (perm == Manifest.permission.POST_NOTIFICATIONS) true
                else ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasNearbyPermissions = results.filterKeys { it != Manifest.permission.POST_NOTIFICATIONS }.values.all { it }
        if (!hasNearbyPermissions) {
            Toast.makeText(context, "Bluetooth and Nearby Wi-Fi permissions are required for offline P2P swarm", Toast.LENGTH_LONG).show()
        }
    }

    val startDestination = if (preferences.hasCompletedOnboarding) "home" else "onboarding"

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Left,
                    animationSpec = tween(280)
                ) + fadeIn(animationSpec = tween(280))
            },
            exitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Left,
                    animationSpec = tween(280)
                ) + fadeOut(animationSpec = tween(280))
            },
            popEnterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Right,
                    animationSpec = tween(280)
                ) + fadeIn(animationSpec = tween(280))
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Right,
                    animationSpec = tween(280)
                ) + fadeOut(animationSpec = tween(280))
            }
        ) {
        composable("onboarding") {
            OnboardingScreen(
                currentAlias = preferences.alias,
                onFinishOnboarding = { newAlias ->
                    scope.launch {
                        app.preferencesRepository.setAlias(newAlias)
                        app.preferencesRepository.setOnboardingCompleted(true)
                        navController.navigate("home") {
                            popUpTo("onboarding") { inclusive = true }
                        }
                    }
                }
            )
        }

        composable("home") {
            HomeScreen(
                deviceAlias = preferences.alias,
                totalResultsCount = allResults.size,
                hasActiveSession = (activeSessionId != null),
                onCreateSwarmClick = {
                    if (!hasNearbyPermissions) {
                        permissionLauncher.launch(nearbyConnectivityPermissions)
                    } else {
                        navController.navigate("create_session")
                    }
                },
                onJoinSwarmClick = {
                    if (!hasNearbyPermissions) {
                        permissionLauncher.launch(nearbyConnectivityPermissions)
                    } else {
                        currentRole = SwarmRole.WORKER
                        app.workerEngine.startDiscovery(preferences.alias)
                        navController.navigate("join_discover")
                    }
                },
                onReturnToRoomClick = {
                    if (currentRole == SwarmRole.COORDINATOR) {
                        navController.navigate("live_room")
                    } else {
                        navController.navigate("join_discover")
                    }
                },
                onViewResultsClick = { navController.navigate("results") },
                onBenchmarkClick = { navController.navigate("benchmark") },
                onSettingsClick = { navController.navigate("settings") },
                onWorkflowLibraryClick = { navController.navigate("workflow_library") },
                onDigitalTwinClick = { navController.navigate("digital_twin") },
                onModelLabClick = { navController.navigate("model_lab") },
                onFederatedLabClick = { navController.navigate("federated_lab") }
            )
        }

        composable("create_session") {
            CreateSessionScreen(
                currentAlias = preferences.alias,
                onBackClick = { navController.popBackStack() },
                onStartSessionClick = { maxWorkers, includeSelf ->
                    val sessionId = UUID.randomUUID().toString()
                    activeSessionId = sessionId
                    currentRole = SwarmRole.COORDINATOR
                    SwarmSessionService.start(context)
                    app.coordinatorEngine.startCoordinatorSession(
                        sessionId = sessionId,
                        alias = preferences.alias,
                        maxWorkers = maxWorkers,
                        includeSelfAsWorker = includeSelf
                    )
                    navController.navigate("live_room")
                }
            )
        }

        composable("join_discover") {
            JoinDiscoverScreen(
                connectionState = workerState,
                discoveredCoordinators = discoveredCoordinators,
                isWorkerPaused = isWorkerPaused,
                completedTasks = workerCompletedTasks,
                currentStage = workerStage,
                onBackClick = {
                    app.workerEngine.stopDiscovery()
                    navController.popBackStack()
                },
                onConnectClick = { endpointId ->
                    app.workerEngine.connectToCoordinator(endpointId)
                },
                onPauseWorkerToggled = { paused ->
                    app.workerEngine.setPaused(paused)
                },
                onDisconnectClick = {
                    app.workerEngine.disconnect()
                }
            )
        }

        composable("live_room") {
            LiveSwarmRoomScreen(
                connectedPeers = coordinatorPeers.values.toList(),
                sessionEvents = sessionEvents,
                onAddBatchClick = { navController.navigate("create_batch") },
                onViewQueueClick = { navController.navigate("task_queue") },
                onViewTopologyClick = { navController.navigate("cluster_topology") },
                onStopSessionClick = {
                    scope.launch {
                        app.coordinatorEngine.stopSession()
                        SwarmSessionService.stop(context)
                        activeSessionId = null
                        navController.navigate("home") {
                            popUpTo("home") { inclusive = true }
                        }
                    }
                }
            )
        }

        composable("cluster_topology") {
            ClusterTopologyScreen(
                coordinatorAlias = preferences.alias,
                peers = coordinatorPeers.values.toList(),
                onBackClick = { navController.popBackStack() }
            )
        }

        composable("create_batch") {
            BatchCreationScreen(
                connectedWorkerCount = coordinatorPeers.size,
                onBackClick = { navController.popBackStack() },
                onDispatchBatch = { uris ->
                    val sessionId = activeSessionId ?: return@BatchCreationScreen
                    scope.launch(Dispatchers.IO) {
                        val newTasks = mutableListOf<TaskEntity>()
                        for (uri in uris) {
                            try {
                                val localFile = app.tempFileManager.copyFromUri(uri, "batch")
                                val inputHash = HashUtils.sha256(localFile)
                                val taskId = UUID.randomUUID().toString()
                                newTasks.add(
                                    TaskEntity(
                                        taskId = taskId,
                                        sessionId = sessionId,
                                        localInputPath = localFile.absolutePath,
                                        inputSizeBytes = localFile.length(),
                                        inputSha256 = inputHash,
                                        taskType = org.swarmos.domain.model.TaskTypes.OCR_MLKIT,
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
                                        createdAt = System.currentTimeMillis(),
                                        updatedAt = System.currentTimeMillis(),
                                        completedAt = null
                                    )
                                )
                            } catch (e: Exception) {
                                // Ignore unreadable file
                            }
                        }
                        if (newTasks.isNotEmpty()) {
                            app.database.taskDao().insertTasks(newTasks)
                        }
                    }
                    navController.navigate("task_queue")
                }
            )
        }

        composable("task_queue") {
            TaskQueueScreen(
                tasks = sessionTasks,
                onBackClick = { navController.popBackStack() },
                onCancelTaskClick = { taskId: String ->
                    scope.launch(Dispatchers.IO) {
                        if (currentRole == SwarmRole.COORDINATOR) {
                            app.coordinatorEngine.cancelTask(taskId)
                        } else {
                            app.database.taskDao().cancelTask(taskId, System.currentTimeMillis())
                        }
                    }
                }
            )
        }

        composable("results") {
            ResultsScreen(
                results = filteredResults,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                onBackClick = { navController.popBackStack() },
                onExportCsvClick = {
                    val csv = ExportUtils.generateCsv(allResults)
                    val intent = ExportUtils.createShareIntent(context, csv, "swarmos_ocr_results.csv", "text/csv")
                    context.startActivity(android.content.Intent.createChooser(intent, "Share OCR Results CSV"))
                },
                onExportTxtClick = {
                    val txt = ExportUtils.generatePlainText(allResults)
                    val intent = ExportUtils.createShareIntent(context, txt, "swarmos_ocr_results.txt", "text/plain")
                    context.startActivity(android.content.Intent.createChooser(intent, "Share OCR Results Text"))
                },
                onDeleteResultClick = { resultId ->
                    scope.launch(Dispatchers.IO) {
                        app.database.resultDao().deleteResult(resultId)
                    }
                },
                onClearAllClick = {
                    scope.launch(Dispatchers.IO) {
                        app.database.resultDao().clearAllResults()
                        app.database.taskDao().clearAllTasks()
                        app.tempFileManager.purgeAllTaskFiles()
                    }
                }
            )
        }

        composable("benchmark") {
            BenchmarkScreen(
                benchmarks = allBenchmarks,
                onBackClick = { navController.popBackStack() },
                onRunBenchmarkClick = {
                    scope.launch {
                        Toast.makeText(context, "Executing Standardized On-Device OCR Benchmark...", Toast.LENGTH_SHORT).show()
                        try {
                            val peerCount = if (coordinatorPeers.isNotEmpty()) coordinatorPeers.size + 1 else 1
                            val run = app.benchmarkRunner.runStandardBenchmark(peerCount = peerCount)
                            Toast.makeText(
                                context,
                                "Benchmark Finished: ${run.durationMs}ms (${run.throughputTasksPerSec} tasks/sec)",
                                Toast.LENGTH_LONG
                            ).show()
                        } catch (e: Exception) {
                            Toast.makeText(context, "Benchmark Error: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onExportBundleClick = {
                    val bundleJson = ExportUtils.exportBenchmarkBundleJson(allBenchmarks)
                    val intent = ExportUtils.createShareIntent(context, bundleJson, "swarmos_benchmark_bundle.json", "application/json")
                    context.startActivity(android.content.Intent.createChooser(intent, "Share Benchmark Experiment Bundle"))
                },
                onExportLatexClick = {
                    val paperTex = org.swarmos.data.export.ResearchPaperExporter.generateCompleteResearchPaperSection(
                        benchmarks = allBenchmarks,
                        simulations = allSimulations
                    )
                    val intent = ExportUtils.createShareIntent(context, paperTex, "swarmos_research_paper_evaluation.tex", "text/plain")
                    context.startActivity(android.content.Intent.createChooser(intent, "Share Scientific Research LaTeX Section"))
                }
            )
        }

        composable("settings") {
            SettingsScreen(
                preferences = preferences,
                onBackClick = { navController.popBackStack() },
                onAliasChanged = { scope.launch { app.preferencesRepository.setAlias(it) } },
                onWorkerOptInChanged = { scope.launch { app.preferencesRepository.setWorkerOptIn(it) } },
                onMaxInFlightChanged = { scope.launch { app.preferencesRepository.setMaxInFlightTasks(it) } },
                onKeepOcrTextChanged = { scope.launch { app.preferencesRepository.setKeepOcrText(it) } },
                onClearAllDataClick = {
                    scope.launch(Dispatchers.IO) {
                        app.database.resultDao().clearAllResults()
                        app.database.taskDao().clearAllTasks()
                        app.database.sessionDao().clearAllSessions()
                        app.database.peerDao().clearAllPeers()
                        app.database.sessionEventDao().clearAllEvents()
                        app.database.benchmarkDao().clearAllBenchmarks()
                        app.database.simulationDao().clearAllSimulations()
                        app.database.federatedDao().clearAllRounds()
                        app.tempFileManager.purgeAllTaskFiles()
                    }
                }
            )
        }

        composable("workflow_library") {
            org.swarmos.presentation.screens.WorkflowLibraryScreen(
                workflowDefinitions = allWorkflows,
                workflowRuns = allWorkflowRuns,
                onBackClick = { navController.popBackStack() },
                onCreateCustomWorkflowClick = { navController.navigate("workflow_composer") },
                onExecuteWorkflow = { def ->
                    scope.launch(Dispatchers.IO) {
                        val runId = app.workflowOrchestrator.startWorkflowRun(def)
                        launch(Dispatchers.Main) {
                            Toast.makeText(context, "Executing DAG: ${def.title}...", Toast.LENGTH_SHORT).show()
                        }
                        val finalRun = app.workflowOrchestrator.executeWorkflowRun(runId, def)
                        launch(Dispatchers.Main) {
                            Toast.makeText(context, "DAG ${def.title}: ${finalRun.state}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            )
        }

        composable("workflow_composer") {
            org.swarmos.presentation.screens.WorkflowComposerScreen(
                onBackClick = { navController.popBackStack() },
                onSaveWorkflow = { customDef ->
                    scope.launch(Dispatchers.IO) {
                        app.database.workflowDao().insertDefinition(
                            org.swarmos.domain.workflow.WorkflowTemplates.toEntity(customDef)
                        )
                        launch(Dispatchers.Main) {
                            Toast.makeText(context, "Registered custom pipeline: ${customDef.title}", Toast.LENGTH_SHORT).show()
                            navController.popBackStack()
                        }
                    }
                }
            )
        }

        composable("digital_twin") {
            org.swarmos.presentation.screens.DigitalTwinScreen(
                simulationHistory = allSimulations,
                onBackClick = { navController.popBackStack() },
                onRunSimulation = { params ->
                    val run = app.digitalTwinSimulator.runSimulation(params)
                    scope.launch(Dispatchers.IO) {
                        app.database.simulationDao().insertSimulation(app.digitalTwinSimulator.toEntity(run))
                    }
                    run
                }
            )
        }

        composable("model_lab") {
            org.swarmos.presentation.screens.ModelLabScreen(
                onBackClick = { navController.popBackStack() }
            )
        }

        composable("federated_lab") {
            org.swarmos.presentation.screens.FederatedLabScreen(
                roundsHistory = allFederatedRounds,
                onBackClick = { navController.popBackStack() },
                onRunRound = { clientCount ->
                    scope.launch(Dispatchers.IO) {
                        val nextRoundNum = (allFederatedRounds.maxOfOrNull { it.roundNumber } ?: 0) + 1
                        val latestRound = allFederatedRounds.firstOrNull()
                        val currentWeights = latestRound?.let {
                            try {
                                kotlinx.serialization.json.Json.decodeFromString<List<Double>>(it.weightsJson)
                            } catch (e: Exception) { listOf(0.5, -0.2, 0.1, 0.8) }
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
                        launch(Dispatchers.Main) {
                            Toast.makeText(context, "Completed Round #$nextRoundNum (Loss: ${aggregatedRound.meanLoss})", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
        }
    }
    }

    // Mutual Auth-Digit Confirmation Dialog (Mandatory on both Coordinator and Worker)
    val activeAuthDigit = coordinatorAuthDigit ?: workerAuthDigit
    if (activeAuthDigit != null) {
        val (endpointId, digits) = activeAuthDigit
        AlertDialog(
            onDismissRequest = {
                if (coordinatorAuthDigit != null) {
                    app.coordinatorEngine.confirmAuthDigits(endpointId, false)
                } else {
                    app.workerEngine.confirmAuthDigits(endpointId, false)
                }
            },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Mutual Key Verification",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Confirm this cryptographic pairing token matches the exact digits shown on the other physical device:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = digits,
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 6.sp
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "UKEY2 Handshake • Never accept if digits differ.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (coordinatorAuthDigit != null) {
                            app.coordinatorEngine.confirmAuthDigits(endpointId, true)
                        } else {
                            app.workerEngine.confirmAuthDigits(endpointId, true)
                        }
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Digits Match & Connect")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (coordinatorAuthDigit != null) {
                            app.coordinatorEngine.confirmAuthDigits(endpointId, false)
                        } else {
                            app.workerEngine.confirmAuthDigits(endpointId, false)
                        }
                    }
                ) {
                    Text("Reject", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}
