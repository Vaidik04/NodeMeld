package org.swarmos.presentation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import org.swarmos.BuildConfig
import org.swarmos.R
import org.swarmos.SwarmApplication
import org.swarmos.data.export.ExportUtils
import org.swarmos.data.export.ResearchPaperExporter
import org.swarmos.domain.model.SwarmRole
import org.swarmos.domain.model.WorkflowDefinition
import org.swarmos.presentation.screens.BatchCreationScreen
import org.swarmos.presentation.screens.BenchmarkScreen
import org.swarmos.presentation.screens.ClusterTopologyScreen
import org.swarmos.presentation.screens.CreateSessionScreen
import org.swarmos.presentation.screens.DigitalTwinScreen
import org.swarmos.presentation.screens.FederatedLabScreen
import org.swarmos.presentation.screens.HomeScreen
import org.swarmos.presentation.screens.JoinDiscoverScreen
import org.swarmos.presentation.screens.LiveSwarmRoomScreen
import org.swarmos.presentation.screens.ModelLabScreen
import org.swarmos.presentation.screens.OnboardingScreen
import org.swarmos.presentation.screens.ResultsScreen
import org.swarmos.presentation.screens.SettingsScreen
import org.swarmos.presentation.screens.TaskQueueScreen
import org.swarmos.presentation.screens.WorkflowComposerScreen
import org.swarmos.presentation.screens.WorkflowLibraryScreen
import org.swarmos.presentation.theme.NodeMeldTheme
import org.swarmos.presentation.viewmodel.HomeViewModel
import org.swarmos.presentation.viewmodel.ResearchLabViewModel
import org.swarmos.presentation.viewmodel.ResultsViewModel
import org.swarmos.presentation.viewmodel.SettingsViewModel
import org.swarmos.presentation.viewmodel.SwarmSessionViewModel
import org.swarmos.transport.TransportMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as SwarmApplication

        setContent {
            val homeVm: HomeViewModel = viewModel()
            val preferences by homeVm.preferences.collectAsState()

            NodeMeldTheme(darkTheme = preferences.isDarkMode ?: isSystemInDarkTheme()) {
                SwarmAppContent(
                    app = app,
                    homeVm = homeVm
                )
            }
        }
    }
}

@Composable
fun SwarmAppContent(
    app: SwarmApplication,
    homeVm: HomeViewModel,
    sessionVm: SwarmSessionViewModel = viewModel(),
    resultsVm: ResultsViewModel = viewModel(),
    researchVm: ResearchLabViewModel = viewModel(),
    settingsVm: SettingsViewModel = viewModel()
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val preferences by homeVm.preferences.collectAsState()
    val isAirgapped by homeVm.isAirgapped.collectAsState()
    val transportMode by homeVm.activeTransportMode.collectAsState()
    val transportLabel = when (transportMode) {
        TransportMode.NEARBY_CLUSTER -> "Nearby Connections"
        TransportMode.NSD_LOCAL_WIFI -> "Local Wi-Fi (NSD)"
        TransportMode.HYBRID_AUTO -> "Hybrid (Nearby + NSD)"
    }

    val activeSessionId by sessionVm.activeSessionId.collectAsState()
    val currentRole by sessionVm.currentRole.collectAsState()
    val coordinatorPeers by sessionVm.coordinatorPeers.collectAsState()
    val coordinatorAuthDigit by sessionVm.coordinatorAuthDigit.collectAsState()
    val workerState by sessionVm.workerState.collectAsState()
    val discoveredCoordinators by sessionVm.discoveredCoordinators.collectAsState()
    val workerAuthDigit by sessionVm.workerAuthDigit.collectAsState()
    val isWorkerPaused by sessionVm.isWorkerPaused.collectAsState()
    val workerCompletedTasks by sessionVm.workerCompletedTasks.collectAsState()
    val workerStage by sessionVm.workerStage.collectAsState()
    val sessionTasks by sessionVm.sessionTasks.collectAsState()
    val sessionEvents by sessionVm.sessionEvents.collectAsState()

    val allResults by resultsVm.allResults.collectAsState()
    val filteredResults by resultsVm.filteredResults.collectAsState()
    val searchQuery by resultsVm.searchQuery.collectAsState()

    val allBenchmarks by researchVm.benchmarks.collectAsState()
    val allWorkflows by researchVm.workflows.collectAsState()
    val allWorkflowRuns by researchVm.workflowRuns.collectAsState()
    val allSimulations by researchVm.simulations.collectAsState()
    val allFederatedRounds by researchVm.federatedRounds.collectAsState()

    LaunchedEffect(Unit) {
        researchVm.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Photo Picker for executing DAG workflows on a real user document image
    var pendingWorkflow by remember { mutableStateOf<WorkflowDefinition?>(null) }
    val workflowImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val def = pendingWorkflow
        pendingWorkflow = null
        if (def != null && uri != null) {
            researchVm.executeWorkflow(def, uri)
        }
    }

    val nearbyPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_ADVERTISE)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }.toTypedArray()
    }

    var hasNearbyPermissions by remember {
        mutableStateOf(
            nearbyPermissions.all { perm ->
                perm == Manifest.permission.POST_NOTIFICATIONS ||
                    ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val permMsg = stringResource(R.string.permission_required_msg)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasNearbyPermissions = results.filterKeys { it != Manifest.permission.POST_NOTIFICATIONS }.values.all { it }
        if (!hasNearbyPermissions) {
            scope.launch { snackbarHostState.showSnackbar(permMsg) }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val topLevelRoutes = setOf("home", "results", "workflow_library", "settings")
    val showBottomBar = currentDestination?.route in topLevelRoutes

    val startDestination = if (preferences.hasCompletedOnboarding) "home" else "onboarding"

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    val items = listOf(
                        Triple("home", stringResource(R.string.nav_swarm), Icons.Default.Hub),
                        Triple("results", stringResource(R.string.nav_results), Icons.Default.Description),
                        Triple("workflow_library", stringResource(R.string.nav_pipelines), Icons.Default.AccountTree),
                        Triple("settings", stringResource(R.string.nav_settings), Icons.Default.Settings)
                    )
                    items.forEach { (route, label, icon) ->
                        val selected = currentDestination?.hierarchy?.any { it.route == route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(imageVector = icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            enterTransition = {
                slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Left, tween(250)) + fadeIn(tween(250))
            },
            exitTransition = {
                slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Left, tween(250)) + fadeOut(tween(250))
            },
            popEnterTransition = {
                slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Right, tween(250)) + fadeIn(tween(250))
            },
            popExitTransition = {
                slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Right, tween(250)) + fadeOut(tween(250))
            }
        ) {
            composable("onboarding") {
                OnboardingScreen(
                    currentAlias = preferences.alias,
                    onFinishOnboarding = { newAlias ->
                        homeVm.completeOnboarding(newAlias)
                        navController.navigate("home") {
                            popUpTo("onboarding") { inclusive = true }
                        }
                    }
                )
            }

            composable("home") {
                HomeScreen(
                    deviceAlias = preferences.alias,
                    totalResultsCount = allResults.size,
                    hasActiveSession = activeSessionId != null,
                    isAirgapped = isAirgapped,
                    appVersion = BuildConfig.VERSION_NAME,
                    transportLabel = transportLabel,
                    onCreateSwarmClick = {
                        if (!hasNearbyPermissions) {
                            permissionLauncher.launch(nearbyPermissions)
                        } else {
                            navController.navigate("create_session")
                        }
                    },
                    onJoinSwarmClick = {
                        if (!hasNearbyPermissions) {
                            permissionLauncher.launch(nearbyPermissions)
                        } else {
                            sessionVm.startWorkerDiscovery(preferences.alias)
                            navController.navigate("join_discover")
                        }
                    },
                    onReturnToRoomClick = {
                        navController.navigate(if (currentRole == SwarmRole.COORDINATOR) "live_room" else "join_discover")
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
                        sessionVm.startCoordinatorSession(preferences.alias, maxWorkers, includeSelf)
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
                        sessionVm.stopWorkerDiscovery()
                        navController.popBackStack()
                    },
                    onConnectClick = { sessionVm.connectToCoordinator(it) },
                    onPauseWorkerToggled = { sessionVm.setWorkerPaused(it) },
                    onDisconnectClick = { sessionVm.disconnectWorker() }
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
                        sessionVm.stopCoordinatorSession()
                        navController.navigate("home") {
                            popUpTo("home") { inclusive = true }
                        }
                    }
                )
            }

            composable("cluster_topology") {
                ClusterTopologyScreen(
                    coordinatorAlias = preferences.alias,
                    peers = coordinatorPeers.values.toList(),
                    transportLabel = transportLabel,
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable("create_batch") {
                BatchCreationScreen(
                    connectedWorkerCount = coordinatorPeers.size,
                    onBackClick = { navController.popBackStack() },
                    onDispatchBatch = { uris ->
                        sessionVm.dispatchBatch(uris)
                        navController.navigate("task_queue")
                    }
                )
            }

            composable("task_queue") {
                TaskQueueScreen(
                    tasks = sessionTasks,
                    onBackClick = { navController.popBackStack() },
                    onCancelTaskClick = { sessionVm.cancelTask(it) }
                )
            }

            composable("results") {
                ResultsScreen(
                    results = filteredResults,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { resultsVm.setSearchQuery(it) },
                    onBackClick = { navController.popBackStack() },
                    onExportCsvClick = {
                        val csv = ExportUtils.generateCsv(allResults)
                        val intent = ExportUtils.createShareIntent(context, csv, "swarmos_ocr_results.csv", "text/csv")
                        context.startActivity(Intent.createChooser(intent, "Share OCR Results CSV"))
                    },
                    onExportTxtClick = {
                        val txt = ExportUtils.generatePlainText(allResults)
                        val intent = ExportUtils.createShareIntent(context, txt, "swarmos_ocr_results.txt", "text/plain")
                        context.startActivity(Intent.createChooser(intent, "Share OCR Results Text"))
                    },
                    onDeleteResultClick = { resultsVm.deleteResult(it) },
                    onClearAllClick = { resultsVm.clearAllResults() }
                )
            }

            composable("benchmark") {
                BenchmarkScreen(
                    benchmarks = allBenchmarks,
                    onBackClick = { navController.popBackStack() },
                    onRunBenchmarkClick = {
                        val peerCount = if (coordinatorPeers.isNotEmpty()) coordinatorPeers.size + 1 else 1
                        researchVm.runBenchmark(peerCount)
                    },
                    onExportBundleClick = {
                        val bundleJson = ExportUtils.exportBenchmarkBundleJson(allBenchmarks)
                        val intent = ExportUtils.createShareIntent(context, bundleJson, "swarmos_benchmark_bundle.json", "application/json")
                        context.startActivity(Intent.createChooser(intent, "Share Benchmark Bundle"))
                    },
                    onExportLatexClick = {
                        val paperTex = ResearchPaperExporter.generateCompleteResearchPaperSection(allBenchmarks, allSimulations)
                        val intent = ExportUtils.createShareIntent(context, paperTex, "swarmos_research_evaluation.tex", "text/plain")
                        context.startActivity(Intent.createChooser(intent, "Share LaTeX Evaluation"))
                    }
                )
            }

            composable("settings") {
                SettingsScreen(
                    preferences = preferences,
                    onBackClick = { navController.popBackStack() },
                    onAliasChanged = { settingsVm.setAlias(it) },
                    onWorkerOptInChanged = { settingsVm.setWorkerOptIn(it) },
                    onMaxInFlightChanged = { settingsVm.setMaxInFlightTasks(it) },
                    onKeepOcrTextChanged = { settingsVm.setKeepOcrText(it) },
                    onTransportModeChanged = { settingsVm.setTransportMode(it) },
                    onClearAllDataClick = { settingsVm.clearAllData() }
                )
            }

            composable("workflow_library") {
                WorkflowLibraryScreen(
                    workflowDefinitions = allWorkflows,
                    workflowRuns = allWorkflowRuns,
                    onBackClick = { navController.popBackStack() },
                    onCreateCustomWorkflowClick = { navController.navigate("workflow_composer") },
                    onExecuteWorkflow = { def ->
                        pendingWorkflow = def
                        workflowImagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }

            composable("workflow_composer") {
                WorkflowComposerScreen(
                    onBackClick = { navController.popBackStack() },
                    onSaveWorkflow = { customDef ->
                        researchVm.saveCustomWorkflow(customDef)
                        navController.popBackStack()
                    }
                )
            }

            composable("digital_twin") {
                DigitalTwinScreen(
                    simulationHistory = allSimulations,
                    onBackClick = { navController.popBackStack() },
                    onRunSimulation = { researchVm.runSimulation(it) }
                )
            }

            composable("model_lab") {
                ModelLabScreen(
                    executors = app.executorRegistry.getAllExecutors(),
                    deviceHealth = app.telemetryCollector.evaluateCurrentHealth(preferences.maxInFlightTasks),
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable("federated_lab") {
                FederatedLabScreen(
                    roundsHistory = allFederatedRounds,
                    onBackClick = { navController.popBackStack() },
                    onRunRound = { researchVm.runFederatedRound(it) }
                )
            }
        }
    }

    val activeAuthDigit = coordinatorAuthDigit ?: workerAuthDigit
    if (activeAuthDigit != null) {
        val (endpointId, digits) = activeAuthDigit
        AlertDialog(
            onDismissRequest = { sessionVm.confirmAuthDigits(endpointId, false) },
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
                        text = stringResource(R.string.dialog_ukey2_title),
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
                        text = stringResource(R.string.dialog_ukey2_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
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
                        text = stringResource(R.string.dialog_ukey2_warning),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { sessionVm.confirmAuthDigits(endpointId, true) },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(stringResource(R.string.action_accept_match))
                }
            },
            dismissButton = {
                TextButton(onClick = { sessionVm.confirmAuthDigits(endpointId, false) }) {
                    Text(stringResource(R.string.action_reject), color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}
