package org.swarmos.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.swarmos.data.local.SimulationRunEntity
import org.swarmos.domain.model.SimulationRun
import org.swarmos.domain.scheduler.SchedulerStrategy
import org.swarmos.domain.simulator.SimulationParameters
import org.swarmos.presentation.components.MetricStatCard
import org.swarmos.presentation.components.SectionHeader
import org.swarmos.presentation.components.SimulatedResearchBanner
import org.swarmos.presentation.components.SwarmBadge
import org.swarmos.presentation.theme.swarmColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DigitalTwinScreen(
    simulationHistory: List<SimulationRunEntity>,
    onBackClick: () -> Unit,
    onRunSimulation: (SimulationParameters) -> SimulationRun
) {
    var seed by remember { mutableLongStateOf(42L) }
    var workerCount by remember { mutableIntStateOf(4) }
    var taskCount by remember { mutableIntStateOf(20) }
    var selectedStrategy by remember { mutableStateOf(SchedulerStrategy.LEAST_IN_FLIGHT) }
    var latestRun by remember { mutableStateOf<SimulationRun?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Digital Twin Simulator",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        SwarmBadge(
                            text = "SIMULATED",
                            color = MaterialTheme.swarmColors.statusSimulated
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Prominent Persistent SIMULATED Banner
            item {
                SimulatedResearchBanner()
            }

            // Latest Run Metrics (if executed)
            if (latestRun != null) {
                val run = latestRun!!
                item {
                    SectionHeader(
                        title = "Virtual Execution Result",
                        subtitle = "Deterministic discrete-event simulation model"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricStatCard(
                            title = "Simulated Makespan",
                            value = "${run.makespanVirtualMs}",
                            unit = "ms",
                            accentColor = MaterialTheme.swarmColors.statusSimulated,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            title = "Virtual Throughput",
                            value = "${run.throughputTasksPerVirtualSec}",
                            unit = "tasks/s",
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Parameter Controls
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Virtual Experiment Parameters",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        // Worker Count
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Simulated Worker Nodes", style = MaterialTheme.typography.bodySmall)
                            SwarmBadge(text = "$workerCount PHONES", color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = workerCount.toFloat(),
                            onValueChange = { workerCount = it.toInt() },
                            valueRange = 1f..8f,
                            steps = 6
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Task Count
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Virtual Workload Tasks", style = MaterialTheme.typography.bodySmall)
                            SwarmBadge(text = "$taskCount TASKS", color = MaterialTheme.colorScheme.secondary)
                        }
                        Slider(
                            value = taskCount.toFloat(),
                            onValueChange = { taskCount = it.toInt() },
                            valueRange = 5f..100f,
                            steps = 18
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text("Scheduler Strategy", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedStrategy == SchedulerStrategy.ROUND_ROBIN,
                                onClick = { selectedStrategy = SchedulerStrategy.ROUND_ROBIN },
                                label = { Text("Round Robin") }
                            )
                            FilterChip(
                                selected = selectedStrategy == SchedulerStrategy.LEAST_IN_FLIGHT,
                                onClick = { selectedStrategy = SchedulerStrategy.LEAST_IN_FLIGHT },
                                label = { Text("Least In Flight") }
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                val params = SimulationParameters(
                                    seed = seed,
                                    workerCount = workerCount,
                                    taskCount = taskCount,
                                    strategy = selectedStrategy
                                )
                                latestRun = onRunSimulation(params)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Execute Digital Twin Run")
                        }
                    }
                }
            }

            // Past Simulation Runs
            if (simulationHistory.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Simulation Logs (${simulationHistory.size})",
                        subtitle = "Persisted virtual cluster runs"
                    )
                }

                items(simulationHistory, key = { it.runId }) { sim ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.swarmColors.statusSimulated.copy(alpha = 0.3f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = sim.strategyName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    SwarmBadge(
                                        text = "${sim.workerCount}W / ${sim.taskCount}T",
                                        color = MaterialTheme.swarmColors.statusSimulated
                                    )
                                }
                                Text(
                                    text = "${sim.makespanVirtualMs} ms (sim)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.swarmColors.statusSimulated
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Throughput: ${sim.throughputTasksPerVirtualSec} t/s • Retries: ${sim.retriesCount} • Seed: ${sim.seed}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
