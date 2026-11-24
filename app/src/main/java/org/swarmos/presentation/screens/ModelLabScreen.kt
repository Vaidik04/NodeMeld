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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.swarmos.presentation.components.CyberCard
import org.swarmos.presentation.components.SectionHeader
import org.swarmos.presentation.components.SwarmBadge
import org.swarmos.presentation.theme.swarmColors

data class ModelCapabilityStatus(
    val modelName: String,
    val taskType: String,
    val runtime: String,
    val version: String,
    val isBundled: Boolean,
    val readiness: String, // "READY_OFFLINE", "UNAVAILABLE", "RESEARCH_EXPERIMENTAL"
    val licenseNotice: String,
    val notes: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelLabScreen(
    onBackClick: () -> Unit
) {
    val modelList = listOf(
        ModelCapabilityStatus(
            modelName = "ML Kit Text Recognition (Latin)",
            taskType = "TASK_TYPE_OCR_MLKIT",
            runtime = "Bundled Native Library (libmlkit_google_ocr_pipeline.so)",
            version = "16.0.1",
            isBundled = true,
            readiness = "READY_OFFLINE",
            licenseNotice = "Apache 2.0 / Google ML Kit Terms",
            notes = "Bundled directly into APK. Runs completely offline without Play Services download requirement."
        ),
        ModelCapabilityStatus(
            modelName = "ML Kit Text Recognition (Devanagari)",
            taskType = "TASK_TYPE_OCR_MLKIT",
            runtime = "Bundled Native Library",
            version = "16.0.1",
            isBundled = true,
            readiness = "READY_OFFLINE",
            licenseNotice = "Apache 2.0 / Google ML Kit Terms",
            notes = "Devanagari script support bundled. Completely offline ready."
        ),
        ModelCapabilityStatus(
            modelName = "On-Device QR / Barcode Scanner",
            taskType = "TASK_TYPE_QR_BARCODE",
            runtime = "Native JVM Image Scanner",
            version = "1.0.0",
            isBundled = true,
            readiness = "READY_OFFLINE",
            licenseNotice = "Apache 2.0 (SwarmOS)",
            notes = "Detects 1D/2D barcodes on-device without network calls."
        ),
        ModelCapabilityStatus(
            modelName = "Image Normalizer & Downscaler",
            taskType = "TASK_TYPE_IMAGE_NORMALIZE",
            runtime = "Android BitmapFactory + ExifInterface",
            version = "1.0.0",
            isBundled = true,
            readiness = "READY_OFFLINE",
            licenseNotice = "Android Open Source Project (AOSP)",
            notes = "Enforces 40MP limit, 2560px edge cap, and EXIF rotation correction."
        ),
        ModelCapabilityStatus(
            modelName = "Text Normalizer",
            taskType = "TASK_TYPE_TEXT_NORMALIZE",
            runtime = "Kotlin Runtime",
            version = "1.0.0",
            isBundled = true,
            readiness = "READY_OFFLINE",
            licenseNotice = "Apache 2.0",
            notes = "Whitespace canonicalization and line formatting."
        ),
        ModelCapabilityStatus(
            modelName = "Pattern Redaction Preview",
            taskType = "TASK_TYPE_PATTERN_REDACT",
            runtime = "Kotlin Regex Engine",
            version = "1.0.0",
            isBundled = true,
            readiness = "READY_OFFLINE",
            licenseNotice = "Apache 2.0",
            notes = "Preview for emails, phone numbers, and IDs. Not certified PII security."
        ),
        ModelCapabilityStatus(
            modelName = "AICore / Gemini Nano",
            taskType = "TASK_TYPE_GENAI",
            runtime = "Android AICore System Service",
            version = "System Dependent",
            isBundled = false,
            readiness = "UNAVAILABLE",
            licenseNotice = "Google On-Device GenAI Terms",
            notes = "Requires physical Pixel 8+ / supported hardware with AICore service enabled. Not available in air-gapped background services."
        )
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Model Compatibility Lab",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        SwarmBadge(
                            text = "AUDIT",
                            color = MaterialTheme.colorScheme.secondary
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                CyberCard(
                    borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Memory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "On-Device Inference Runtime Audit",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Every enabled model runs locally with disclosed licenses and zero just-in-time cloud downloads.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Evaluated Executors & Models",
                    subtitle = "Readiness state and runtime provenance"
                )
            }

            items(modelList) { model ->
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
                            Text(
                                text = model.modelName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            SwarmBadge(
                                text = model.readiness,
                                color = when (model.readiness) {
                                    "READY_OFFLINE" -> MaterialTheme.swarmColors.statusSucceeded
                                    "RESEARCH_EXPERIMENTAL" -> MaterialTheme.swarmColors.statusOffered
                                    else -> MaterialTheme.swarmColors.statusQueued
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Task Type: ${model.taskType}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Runtime: ${model.runtime}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = model.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "License: ${model.licenseNotice}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
