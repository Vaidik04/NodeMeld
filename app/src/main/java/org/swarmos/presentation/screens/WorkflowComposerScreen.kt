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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.swarmos.domain.model.ExecutionPolicy
import org.swarmos.domain.model.TaskTypes
import org.swarmos.domain.model.WorkflowDefinition
import org.swarmos.domain.model.WorkflowEdge
import org.swarmos.domain.model.WorkflowNodeSpec
import org.swarmos.domain.workflow.ValidationResult
import org.swarmos.domain.workflow.WorkflowValidator
import org.swarmos.presentation.components.CyberCard
import org.swarmos.presentation.components.SectionHeader
import org.swarmos.presentation.components.SwarmBadge
import org.swarmos.presentation.theme.swarmColors
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkflowComposerScreen(
    onBackClick: () -> Unit,
    onSaveWorkflow: (WorkflowDefinition) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var chainSequentially by remember { mutableStateOf(true) }

    // Allowlisted stages
    val stageSpecs = remember {
        mutableStateListOf(
            WorkflowNodeSpec(
                nodeId = "stage_1",
                title = "Image Preprocessing",
                taskType = TaskTypes.IMAGE_NORMALIZE,
                executionPolicy = ExecutionPolicy.COORDINATOR_ONLY
            ),
            WorkflowNodeSpec(
                nodeId = "stage_2",
                title = "Distributed OCR Extraction",
                taskType = TaskTypes.OCR_MLKIT,
                executionPolicy = ExecutionPolicy.ELIGIBLE_WORKERS
            )
        )
    }

    val availableTaskTypes = listOf(
        Pair(TaskTypes.IMAGE_NORMALIZE, "Image Normalization (EXIF & Scale)"),
        Pair(TaskTypes.OCR_MLKIT, "Bundled ML Kit Text OCR"),
        Pair(TaskTypes.QR_BARCODE, "On-Device QR / Barcode Scan"),
        Pair(TaskTypes.TEXT_NORMALIZE, "Text Normalization & Canonicalization"),
        Pair(TaskTypes.PATTERN_REDACT, "PII Pattern Redaction Preview")
    )

    var addStageMenuExpanded by remember { mutableStateOf(false) }

    // Live DAG construction and validation
    val currentWorkflowDef by remember(title, description, stageSpecs, chainSequentially) {
        derivedStateOf {
            val edges = if (chainSequentially && stageSpecs.size > 1) {
                stageSpecs.zipWithNext { a, b ->
                    WorkflowEdge(fromNodeId = a.nodeId, toNodeId = b.nodeId)
                }
            } else {
                emptyList()
            }
            WorkflowDefinition(
                workflowId = "custom_dag_${System.currentTimeMillis()}",
                version = 1,
                title = title.ifBlank { "Custom DAG Pipeline" },
                description = description.ifBlank { "User composed pipeline" },
                nodes = stageSpecs.toList(),
                edges = edges
            )
        }
    }

    val validationResult by remember(currentWorkflowDef) {
        derivedStateOf {
            if (stageSpecs.isEmpty()) {
                Pair(false, listOf("Pipeline must contain at least 1 stage"))
            } else {
                when (val res = WorkflowValidator.validate(currentWorkflowDef)) {
                    is ValidationResult.Valid -> Pair(true, emptyList<String>())
                    is ValidationResult.Invalid -> Pair(false, res.errors)
                }
            }
        }
    }

    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "DAG Composer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        SwarmBadge(
                            text = "INTERACTIVE",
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
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Pipeline Info
            CyberCard(
                borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            ) {
                Text(
                    text = "Pipeline Definition",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Pipeline Title") },
                    placeholder = { Text("e.g. Document Analysis Pipeline") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    placeholder = { Text("e.g. Multi-stage OCR and redaction pipeline") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            // Stage Sequence Section
            SectionHeader(
                title = "Pipeline Stages (${stageSpecs.size})",
                subtitle = "Allowlisted on-device task executors in dependency order",
                action = {
                    Box {
                        OutlinedButton(
                            onClick = { addStageMenuExpanded = true },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Stage")
                        }
                        DropdownMenu(
                            expanded = addStageMenuExpanded,
                            onDismissRequest = { addStageMenuExpanded = false }
                        ) {
                            availableTaskTypes.forEach { (type, label) ->
                                DropdownMenuItem(
                                    text = { Text(label, style = MaterialTheme.typography.bodyMedium) },
                                    onClick = {
                                        addStageMenuExpanded = false
                                        val newIndex = stageSpecs.size + 1
                                        stageSpecs.add(
                                            WorkflowNodeSpec(
                                                nodeId = "stage_$newIndex",
                                                title = label.substringBefore(" ("),
                                                taskType = type,
                                                executionPolicy = if (type == TaskTypes.IMAGE_NORMALIZE) ExecutionPolicy.COORDINATOR_ONLY else ExecutionPolicy.ELIGIBLE_WORKERS
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            )

            // Stages Cards
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                stageSpecs.forEachIndexed { index, stage ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = stage.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = stage.taskType,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            if (stageSpecs.size > 1) {
                                IconButton(
                                    onClick = { stageSpecs.removeAt(index) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Remove Stage",
                                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (index < stageSpecs.size - 1 && chainSequentially) {
                        Icon(
                            imageVector = Icons.Default.ArrowDownward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .size(16.dp)
                        )
                    }
                }
            }

            // Sequential Chain Switch
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Chain Stages Sequentially",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Each stage receives predecessor outputs as input in Kahn topological order.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = chainSequentially,
                        onCheckedChange = { chainSequentially = it }
                    )
                }
            }

            // Live Validation Badge Card
            val (isValid, errors) = validationResult
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isValid) MaterialTheme.swarmColors.statusSucceeded.copy(alpha = 0.12f) else MaterialTheme.swarmColors.statusFailed.copy(alpha = 0.12f)
                ),
                border = BorderStroke(1.dp, if (isValid) MaterialTheme.swarmColors.statusSucceeded.copy(alpha = 0.4f) else MaterialTheme.swarmColors.statusFailed.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isValid) Icons.Default.CheckCircle else Icons.Default.Error,
                        contentDescription = null,
                        tint = if (isValid) MaterialTheme.swarmColors.statusSucceeded else MaterialTheme.swarmColors.statusFailed,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isValid) "VALID ACYCLIC DAG" else "VALIDATION ERROR",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isValid) MaterialTheme.swarmColors.statusSucceeded else MaterialTheme.swarmColors.statusFailed
                        )
                        if (isValid) {
                            Text(
                                text = "Pipeline is strictly acyclic and ready for distributed execution.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = errors.firstOrNull() ?: "Invalid DAG structure",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Save Pipeline Button
            Button(
                onClick = {
                    if (isValid) {
                        onSaveWorkflow(currentWorkflowDef)
                    }
                },
                enabled = isValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(imageVector = Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Register Custom Pipeline into Swarm", fontWeight = FontWeight.SemiBold)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    androidx.compose.material3.DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        content = content
    )
}
