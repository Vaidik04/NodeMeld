package org.swarmos.presentation.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.swarmos.data.local.SimulationRunEntity
import org.swarmos.domain.model.SimulationRun
import org.swarmos.domain.scheduler.SchedulerStrategy
import org.swarmos.domain.simulator.DigitalTwinSimulator
import org.swarmos.domain.simulator.SimulationParameters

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
                title = { Text("Digital Twin Research Lab") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Prominent Persistent SIMULATED Banner
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.size(12.dp))
                        Column {
                            Text(
                                text = "SIMULATED DIGITAL TWIN ENVIRONMENT",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Virtual-time discrete event simulation. Results are never combined with real physical device benchmarks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // Parameter Controls
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Simulation Parameters",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        // Worker Count
                        Text(
                            text = "Simulated Heterogeneous Workers: $workerCount",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = workerCount.toFloat(),
                            onValueChange = { workerCount = it.toInt() },
                            valueRange = 2f..16f,
                            steps = 13
                        )

                        // Task Count
                        Text(
                            text = "Batch Task Count: $taskCount tasks",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = taskCount.toFloat(),
                            onValueChange = { taskCount = it.toInt() },
                            valueRange = 5f..50f,
                            steps = 8
                        )

                        // Seed Selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Deterministic Seed: $seed", style = MaterialTheme.typography.bodyMedium)
                            Button(onClick = { seed = (1..999).random().toLong() }) {
                                Text("New Seed")
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Scheduler Policy:",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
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
                                label = { Text("Least In-Flight") }
                            )
                            FilterChip(
                                selected = selectedStrategy == SchedulerStrategy.COST_AWARE,
                                onClick = { selectedStrategy = SchedulerStrategy.COST_AWARE },
                                label = { Text("Cost-Aware") }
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
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Run Deterministic Simulation")
                        }
                    }
                }
            }

            // Latest Run Output Card
            if (latestRun != null) {
                val r = latestRun!!
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "SIMULATED TRACE OUTCOME",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Seed: ${r.seed}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Virtual Makespan", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        text = "${r.makespanVirtualMs} ms",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Column {
                                    Text("Throughput", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        text = "${r.throughputTasksPerVirtualSec} t/s",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Policy: ${r.strategyName} | Workers: ${r.workerCount} | Tasks: ${r.taskCount}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Retries: ${r.retriesCount} | Permanent Failures: ${r.failedTasksCount} | Wasted In-Flight: ${r.wastedWorkCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Historical Runs
            if (simulationHistory.isNotEmpty()) {
                item {
                    Text(
                        text = "Recorded Simulation Experiments",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(simulationHistory) { hist ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.error,
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = "SIMULATED",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(
                                        text = hist.strategyName,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                Text(
                                    text = "${hist.workerCount} workers, ${hist.taskCount} tasks, seed ${hist.seed}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${hist.makespanVirtualMs} ms",
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "${hist.throughputTasksPerVirtualSec} t/s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

