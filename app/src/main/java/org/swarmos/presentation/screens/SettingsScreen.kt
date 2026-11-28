package org.swarmos.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.swarmos.data.local.UserPreferences
import org.swarmos.presentation.components.SwarmCard
import org.swarmos.presentation.components.SectionHeader
import org.swarmos.presentation.components.SwarmBadge
import org.swarmos.presentation.theme.swarmColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    onBackClick: () -> Unit,
    onAliasChanged: (String) -> Unit,
    onWorkerOptInChanged: (Boolean) -> Unit,
    onMaxInFlightChanged: (Int) -> Unit,
    onKeepOcrTextChanged: (Boolean) -> Unit,
    onTransportModeChanged: (String) -> Unit = {},
    onClearAllDataClick: () -> Unit
) {
    var aliasText by remember(preferences.alias) { mutableStateOf(preferences.alias) }
    var inFlightValue by remember(preferences.maxInFlightTasks) { mutableFloatStateOf(preferences.maxInFlightTasks.toFloat()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Settings & Research",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        SwarmBadge(
                            text = "LOCAL CONFIG",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .verticalScroll(scrollState)
        ) {
            SectionHeader(
                title = "Device Cluster Identity",
                subtitle = "Local alias broadcasted during Nearby Connections discovery"
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = aliasText,
                onValueChange = {
                    if (it.length <= 24) {
                        aliasText = it
                        if (it.isNotBlank()) onAliasChanged(it.trim())
                    }
                },
                label = { Text("Device Cluster Alias") },
                supportingText = { Text("${aliasText.length}/24 characters") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            SectionHeader(
                title = "Worker Limits & Scheduling",
                subtitle = "Concurrency limits and local storage behavior"
            )

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Worker Mode Participation",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Allow coordinator phones to send OCR jobs to this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = preferences.workerOptIn,
                            onCheckedChange = onWorkerOptInChanged
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Max Concurrent Tasks",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        SwarmBadge(
                            text = "${inFlightValue.toInt()} TASKS",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = inFlightValue,
                        onValueChange = {
                            inFlightValue = it
                            onMaxInFlightChanged(it.toInt())
                        },
                        valueRange = 1f..4f,
                        steps = 2
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Persist Completed OCR Text",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Store recognized text in local Room database for search and export.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = preferences.keepOcrText,
                            onCheckedChange = onKeepOcrTextChanged
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Peer Transport Mode",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "NEARBY_CLUSTER" to "Nearby P2P",
                            "NSD_LOCAL_WIFI" to "Local Wi-Fi",
                            "HYBRID_AUTO" to "Hybrid"
                        ).forEach { (modeKey, label) ->
                            androidx.compose.material3.FilterChip(
                                selected = preferences.transportMode == modeKey,
                                onClick = { onTransportModeChanged(modeKey) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            SectionHeader(
                title = "Research Diagnostics & Fault Injection",
                subtitle = "Evaluate protocol durability under artificial transmission failures"
            )

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.swarmColors.airgapWarning.copy(alpha = 0.35f))
            ) {
                var injectionEnabled by remember { mutableStateOf(org.swarmos.domain.failure.FailureInjector.config.enableInjection) }
                var corruptHash by remember { mutableStateOf(org.swarmos.domain.failure.FailureInjector.config.injectCorruptHash) }

                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Default.BugReport,
                                contentDescription = null,
                                tint = MaterialTheme.swarmColors.airgapWarning,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Fault Injection Engine",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Simulate hash corruption and disconnects.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = injectionEnabled,
                            onCheckedChange = {
                                injectionEnabled = it
                                org.swarmos.domain.failure.FailureInjector.config = org.swarmos.domain.failure.FailureInjector.config.copy(
                                    enableInjection = it
                                )
                            }
                        )
                    }

                    if (injectionEnabled) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Inject Corrupt SHA-256 Hash",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Switch(
                                checked = corruptHash,
                                onCheckedChange = {
                                    corruptHash = it
                                    org.swarmos.domain.failure.FailureInjector.config = org.swarmos.domain.failure.FailureInjector.config.copy(
                                        injectCorruptHash = it
                                    )
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            SectionHeader(
                title = "Privacy & Verification",
                subtitle = "Air-gap guarantees and local storage policies"
            )

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    TextButton(onClick = { showPrivacyPolicy = true }) {
                        Icon(imageVector = Icons.Default.Security, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("View NodeMeld Offline Privacy Policy")
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Build Version: 1.1.0 • Engine: Bundled ML Kit 16.0.1 • Schema: v3",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = { showDeleteConfirm = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(imageVector = Icons.Default.DeleteForever, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Purge Database Records & Cache", fontWeight = FontWeight.SemiBold)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("Erase All NodeMeld Data?") },
                text = { Text("This will permanently delete all task records, OCR results, benchmarks, DAG runs, and purge all temporary files from device storage. This action cannot be reversed.") },
                confirmButton = {
                    Button(
                        onClick = {
                            showDeleteConfirm = false
                            onClearAllDataClick()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Erase All Data")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        if (showPrivacyPolicy) {
            AlertDialog(
                onDismissRequest = { showPrivacyPolicy = false },
                title = { Text("NodeMeld Offline Privacy Policy") },
                text = {
                    Text(
                        "1. NodeMeld operates 100% offline with NO cloud servers, NO user accounts, and NO analytics or telemetry SDKs.\n\n" +
                        "2. All document transfers occur strictly peer-to-peer over local encrypted Wi-Fi Direct and Bluetooth to user-approved nearby phones.\n\n" +
                        "3. Mutual authentication digits must match and be manually accepted on both screens before any connection is opened.\n\n" +
                        "4. Temporary image files on worker devices are purged immediately upon task execution.\n\n" +
                        "5. You have full local control to search, export, or erase all history."
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showPrivacyPolicy = false }) {
                        Text("Close")
                    }
                }
            )
        }
    }
}
