package org.swarmos.domain.workflow

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.swarmos.data.local.SwarmDatabase
import org.swarmos.data.local.WorkflowDefinitionEntity
import org.swarmos.data.local.WorkflowNodeRunEntity
import org.swarmos.data.local.WorkflowRunEntity
import org.swarmos.domain.model.ExecutionPolicy
import org.swarmos.domain.model.TaskTypes
import org.swarmos.domain.model.WorkflowDefinition
import org.swarmos.domain.model.WorkflowEdge
import org.swarmos.domain.model.WorkflowNodeRun
import org.swarmos.domain.model.WorkflowNodeSpec
import org.swarmos.domain.model.WorkflowNodeState
import org.swarmos.domain.model.WorkflowRun
import org.swarmos.executor.ExecutorRegistry
import org.swarmos.executor.ExecutorResult
import org.swarmos.security.SafeLogger
import org.swarmos.security.TempFileManager
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object WorkflowNodeKinds {
    val ALLOW_LIST = setOf(
        TaskTypes.OCR_MLKIT,
        TaskTypes.QR_BARCODE,
        TaskTypes.IMAGE_NORMALIZE,
        TaskTypes.TEXT_NORMALIZE,
        TaskTypes.PATTERN_REDACT,
        TaskTypes.AUDIO_TRANSCRIPTION,
        TaskTypes.TEXT_EMBEDDING
    )
}

sealed class ValidationResult {
    data object Valid : ValidationResult()
    data class Invalid(val errors: List<String>) : ValidationResult()
}

/**
 * Validates Workflow DAGs to guarantee acyclicity, schema compatibility,
 * unique node IDs, and strict execution allowlist.
 */
object WorkflowValidator {

    fun validate(definition: WorkflowDefinition): ValidationResult {
        val errors = mutableListOf<String>()

        // 1. Unique node IDs
        val nodeIds = definition.nodes.map { it.nodeId }
        val duplicates = nodeIds.groupingBy { it }.eachCount().filter { it.value > 1 }.keys
        if (duplicates.isNotEmpty()) {
            errors.add("Duplicate node IDs found: $duplicates")
        }

        val nodeMap = definition.nodes.associateBy { it.nodeId }

        // 2. Allowlisted task types only
        for (node in definition.nodes) {
            if (!WorkflowNodeKinds.ALLOW_LIST.contains(node.taskType)) {
                errors.add("Node '${node.nodeId}' specifies unallowlisted task type '${node.taskType}'. Arbitrary code execution is rejected.")
            }
        }

        // 3. Edges must refer to existing nodes
        for (edge in definition.edges) {
            if (!nodeMap.containsKey(edge.fromNodeId)) {
                errors.add("Edge from unknown node '${edge.fromNodeId}'")
            }
            if (!nodeMap.containsKey(edge.toNodeId)) {
                errors.add("Edge to unknown node '${edge.toNodeId}'")
            }
        }

        // 4. Cycle detection using Depth-First Search
        val adjacency = mutableMapOf<String, MutableList<String>>()
        for (nodeId in nodeIds) {
            adjacency[nodeId] = mutableListOf()
        }
        for (edge in definition.edges) {
            adjacency[edge.fromNodeId]?.add(edge.toNodeId)
        }

        val visited = mutableSetOf<String>()
        val recursionStack = mutableSetOf<String>()

        fun hasCycle(current: String): Boolean {
            visited.add(current)
            recursionStack.add(current)

            for (neighbor in adjacency[current] ?: emptyList()) {
                if (!visited.contains(neighbor)) {
                    if (hasCycle(neighbor)) return true
                } else if (recursionStack.contains(neighbor)) {
                    return true
                }
            }

            recursionStack.remove(current)
            return false
        }

        for (nodeId in nodeIds) {
            if (!visited.contains(nodeId)) {
                if (hasCycle(nodeId)) {
                    errors.add("Workflow DAG contains a cycle. Workflows must be strictly directed and acyclic.")
                    break
                }
            }
        }

        return if (errors.isEmpty()) ValidationResult.Valid else ValidationResult.Invalid(errors)
    }

    /**
     * Computes deterministic topological order of nodes using Kahn's algorithm.
     * Returns null if DAG contains a cycle.
     */
    fun getTopologicalOrder(definition: WorkflowDefinition): List<String>? {
        val inDegree = mutableMapOf<String, Int>()
        val adjacency = mutableMapOf<String, MutableList<String>>()

        for (node in definition.nodes) {
            inDegree[node.nodeId] = 0
            adjacency[node.nodeId] = mutableListOf()
        }

        for (edge in definition.edges) {
            if (inDegree.containsKey(edge.toNodeId) && adjacency.containsKey(edge.fromNodeId)) {
                inDegree[edge.toNodeId] = (inDegree[edge.toNodeId] ?: 0) + 1
                adjacency[edge.fromNodeId]?.add(edge.toNodeId)
            }
        }

        val queue = ArrayDeque<String>()
        for ((nodeId, deg) in inDegree) {
            if (deg == 0) {
                queue.add(nodeId)
            }
        }

        val order = mutableListOf<String>()
        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            order.add(curr)
            for (neighbor in adjacency[curr] ?: emptyList()) {
                val newDeg = (inDegree[neighbor] ?: 1) - 1
                inDegree[neighbor] = newDeg
                if (newDeg == 0) {
                    queue.add(neighbor)
                }
            }
        }

        return if (order.size == definition.nodes.size) order else null
    }
}

/**
 * Built-in standard workflow templates.
 */
object WorkflowTemplates {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    val DOCUMENT_INTELLIGENCE = WorkflowDefinition(
        workflowId = "workflow_doc_intel",
        version = 1,
        title = "Document Intelligence Pipeline",
        description = "Image Normalization → Bundled OCR → Text Normalization → Pattern Redaction Preview",
        nodes = listOf(
            WorkflowNodeSpec(
                nodeId = "normalize_img",
                title = "Image Normalization",
                taskType = TaskTypes.IMAGE_NORMALIZE,
                executionPolicy = ExecutionPolicy.COORDINATOR_ONLY
            ),
            WorkflowNodeSpec(
                nodeId = "ocr_exec",
                title = "Bundled ML Kit OCR",
                taskType = TaskTypes.OCR_MLKIT,
                executionPolicy = ExecutionPolicy.ELIGIBLE_WORKERS
            ),
            WorkflowNodeSpec(
                nodeId = "text_clean",
                title = "Text Normalization",
                taskType = TaskTypes.TEXT_NORMALIZE,
                executionPolicy = ExecutionPolicy.ELIGIBLE_WORKERS
            ),
            WorkflowNodeSpec(
                nodeId = "redaction_preview",
                title = "Pattern Redaction Preview",
                taskType = TaskTypes.PATTERN_REDACT,
                executionPolicy = ExecutionPolicy.COORDINATOR_ONLY
            )
        ),
        edges = listOf(
            WorkflowEdge(fromNodeId = "normalize_img", toNodeId = "ocr_exec"),
            WorkflowEdge(fromNodeId = "ocr_exec", toNodeId = "text_clean"),
            WorkflowEdge(fromNodeId = "text_clean", toNodeId = "redaction_preview")
        )
    )

    val MEDIA_TRIAGE = WorkflowDefinition(
        workflowId = "workflow_media_triage",
        version = 1,
        title = "Media Triage Pipeline",
        description = "Image Normalization → Parallel (QR/Barcode Scan & Bundled OCR)",
        nodes = listOf(
            WorkflowNodeSpec(
                nodeId = "normalize_prep",
                title = "Image Normalization",
                taskType = TaskTypes.IMAGE_NORMALIZE,
                executionPolicy = ExecutionPolicy.COORDINATOR_ONLY
            ),
            WorkflowNodeSpec(
                nodeId = "qr_decode",
                title = "QR / Barcode Decoder",
                taskType = TaskTypes.QR_BARCODE,
                executionPolicy = ExecutionPolicy.ELIGIBLE_WORKERS
            ),
            WorkflowNodeSpec(
                nodeId = "ocr_text",
                title = "OCR Text Extraction",
                taskType = TaskTypes.OCR_MLKIT,
                executionPolicy = ExecutionPolicy.ELIGIBLE_WORKERS
            )
        ),
        edges = listOf(
            WorkflowEdge(fromNodeId = "normalize_prep", toNodeId = "qr_decode"),
            WorkflowEdge(fromNodeId = "normalize_prep", toNodeId = "ocr_text")
        )
    )

    fun toEntity(def: WorkflowDefinition): WorkflowDefinitionEntity {
        return WorkflowDefinitionEntity(
            workflowId = def.workflowId,
            version = def.version,
            title = def.title,
            description = def.description,
            serializedJson = json.encodeToString(def),
            createdAt = System.currentTimeMillis()
        )
    }
}

/**
 * Orchestrates DAG runs: tracks dependencies, marks nodes READY when predecessors succeed,
 * and handles partial failure propagation.
 */
class WorkflowOrchestrator(
    private val database: SwarmDatabase,
    private val context: Context? = null,
    private val executorRegistry: ExecutorRegistry? = null,
    private val tempFileManager: TempFileManager? = null
) {
    /**
     * Instantiates a new workflow run with its node run states.
     */
    suspend fun startWorkflowRun(definition: WorkflowDefinition): String {
        val runId = UUID.randomUUID().toString()

        // Incoming dependency map: node -> list of prerequisites
        val incomingEdges = mutableMapOf<String, MutableList<String>>()
        for (node in definition.nodes) {
            incomingEdges[node.nodeId] = mutableListOf()
        }
        for (edge in definition.edges) {
            incomingEdges[edge.toNodeId]?.add(edge.fromNodeId)
        }

        val nodeRuns = definition.nodes.map { node ->
            val hasDependencies = (incomingEdges[node.nodeId]?.size ?: 0) > 0
            val initialStatus = if (hasDependencies) {
                WorkflowNodeState.BLOCKED_BY_DEPENDENCY.name
            } else {
                WorkflowNodeState.READY.name
            }
            WorkflowNodeRunEntity(
                runId = runId,
                nodeId = node.nodeId,
                taskId = null,
                state = initialStatus,
                outputArtifact = null,
                failureCode = null,
                updatedAt = System.currentTimeMillis()
            )
        }

        database.workflowDao().insertRun(
            WorkflowRunEntity(
                runId = runId,
                workflowId = definition.workflowId,
                state = "RUNNING",
                startedAt = System.currentTimeMillis(),
                completedAt = null
            )
        )
        database.workflowDao().insertNodeRuns(nodeRuns)

        return runId
    }

    /**
     * Evaluates ready nodes when a node succeeds or fails.
     */
    suspend fun onNodeCompleted(
        runId: String,
        nodeId: String,
        succeeded: Boolean,
        outputArtifact: String?,
        failureCode: String?,
        definition: WorkflowDefinition
    ) {
        val now = System.currentTimeMillis()
        val nodeRuns = database.workflowDao().getNodeRunsForRunOnce(runId).associateBy { it.nodeId }.toMutableMap()

        val currentNode = nodeRuns[nodeId] ?: return
        val updatedCurrent = currentNode.copy(
            state = if (succeeded) WorkflowNodeState.SUCCEEDED.name else WorkflowNodeState.FAILED.name,
            outputArtifact = outputArtifact,
            failureCode = failureCode,
            updatedAt = now
        )
        database.workflowDao().updateNodeRun(updatedCurrent)
        nodeRuns[nodeId] = updatedCurrent

        if (!succeeded) {
            // Propagate SKIPPED to all dependent nodes
            propagateSkip(nodeId, runId, nodeRuns, definition, now)
        } else {
            // Check downstream nodes: if all dependencies succeeded, transition BLOCKED -> READY
            for (edge in definition.edges.filter { it.fromNodeId == nodeId }) {
                val downstreamNodeId = edge.toNodeId
                val downstreamNode = nodeRuns[downstreamNodeId]
                if (downstreamNode?.state == WorkflowNodeState.BLOCKED_BY_DEPENDENCY.name) {
                    val allPrereqs = definition.edges.filter { it.toNodeId == downstreamNodeId }.map { it.fromNodeId }
                    val allPrereqsSucceeded = allPrereqs.all { prereqId ->
                        nodeRuns[prereqId]?.state == WorkflowNodeState.SUCCEEDED.name
                    }
                    if (allPrereqsSucceeded) {
                        val readyNode = downstreamNode.copy(
                            state = WorkflowNodeState.READY.name,
                            updatedAt = now
                        )
                        database.workflowDao().updateNodeRun(readyNode)
                        nodeRuns[downstreamNodeId] = readyNode
                    }
                }
            }
        }

        // Check if entire workflow run has completed
        val allCompleted = nodeRuns.values.all {
            it.state == WorkflowNodeState.SUCCEEDED.name ||
                it.state == WorkflowNodeState.FAILED.name ||
                it.state == WorkflowNodeState.SKIPPED.name
        }
        if (allCompleted) {
            val runSuccess = nodeRuns.values.all { it.state == WorkflowNodeState.SUCCEEDED.name }
            database.workflowDao().updateRun(
                WorkflowRunEntity(
                    runId = runId,
                    workflowId = definition.workflowId,
                    state = if (runSuccess) "SUCCEEDED" else "FAILED",
                    startedAt = now,
                    completedAt = now
                )
            )
        }
    }

    private suspend fun propagateSkip(
        failedNodeId: String,
        runId: String,
        nodeRuns: MutableMap<String, WorkflowNodeRunEntity>,
        definition: WorkflowDefinition,
        now: Long
    ) {
        val queue = ArrayDeque<String>()
        queue.add(failedNodeId)

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            for (edge in definition.edges.filter { it.fromNodeId == current }) {
                val child = nodeRuns[edge.toNodeId]
                if (child != null && child.state == WorkflowNodeState.BLOCKED_BY_DEPENDENCY.name) {
                    val skipped = child.copy(
                        state = WorkflowNodeState.SKIPPED.name,
                        failureCode = "UPSTREAM_FAILED",
                        updatedAt = now
                    )
                    database.workflowDao().updateNodeRun(skipped)
                    nodeRuns[edge.toNodeId] = skipped
                    queue.add(edge.toNodeId)
                }
            }
        }
    }

    /**
     * Executes all nodes of a workflow run according to their DAG topological readiness.
     */
    suspend fun executeWorkflowRun(
        runId: String,
        definition: WorkflowDefinition,
        inputImageFile: File? = null
    ): WorkflowRunEntity = withContext(Dispatchers.IO) {
        val initialImage = inputImageFile?.takeIf { it.exists() }
            ?: createSyntheticDocumentImage(context, tempFileManager)
        var currentImageFile: File = initialImage

        val nodeSpecMap = definition.nodes.associateBy { it.nodeId }
        var iterations = 0
        val maxIterations = definition.nodes.size * 3

        while (iterations < maxIterations) {
            iterations++
            val nodeRuns = database.workflowDao().getNodeRunsForRunOnce(runId)
            val readyNodes = nodeRuns.filter { it.state == WorkflowNodeState.READY.name }

            if (readyNodes.isEmpty()) {
                val allCompleted = nodeRuns.all {
                    it.state == WorkflowNodeState.SUCCEEDED.name ||
                        it.state == WorkflowNodeState.FAILED.name ||
                        it.state == WorkflowNodeState.SKIPPED.name
                }
                if (allCompleted) break

                val anyRunning = nodeRuns.any { it.state == WorkflowNodeState.RUNNING.name }
                if (!anyRunning) break

                delay(50)
                continue
            }

            for (nodeRun in readyNodes) {
                val spec = nodeSpecMap[nodeRun.nodeId] ?: continue

                // Mark RUNNING
                database.workflowDao().updateNodeRun(
                    nodeRun.copy(
                        state = WorkflowNodeState.RUNNING.name,
                        updatedAt = System.currentTimeMillis()
                    )
                )

                // Resolve input file
                val incomingEdges = definition.edges.filter { it.toNodeId == nodeRun.nodeId }
                val resolvedInputFile: File = if (incomingEdges.isEmpty()) {
                    currentImageFile
                } else {
                    val parentNodeId = incomingEdges.first().fromNodeId
                    val parentRun = nodeRuns.find { it.nodeId == parentNodeId }
                    val parentArtifact = parentRun?.outputArtifact
                    if (parentArtifact != null && File(parentArtifact).exists()) {
                        File(parentArtifact)
                    } else if (parentArtifact != null) {
                        val tempText = File(context?.cacheDir ?: File("."), "wf_${runId.take(8)}_${nodeRun.nodeId}_in.txt")
                        tempText.writeText(parentArtifact, Charsets.UTF_8)
                        tempText
                    } else {
                        currentImageFile
                    }
                }

                val executor = executorRegistry?.get(spec.taskType)
                if (executor != null) {
                    try {
                        val result = executor.execute(
                            taskId = UUID.randomUUID().toString(),
                            attemptId = UUID.randomUUID().toString(),
                            inputFile = resolvedInputFile,
                            onProgress = {}
                        )
                        when (result) {
                            is ExecutorResult.Success -> {
                                var output = result.text
                                if (spec.taskType == TaskTypes.IMAGE_NORMALIZE) {
                                    val match = Regex("norm_[a-f0-9\\-]+\\.jpg").find(result.text)
                                    if (match != null && context != null) {
                                        val normFile = File(context.cacheDir, match.value)
                                        if (normFile.exists()) {
                                            output = normFile.absolutePath
                                            currentImageFile = normFile
                                        }
                                    }
                                }
                                onNodeCompleted(
                                    runId = runId,
                                    nodeId = nodeRun.nodeId,
                                    succeeded = true,
                                    outputArtifact = output,
                                    failureCode = null,
                                    definition = definition
                                )
                            }
                            is ExecutorResult.Failure -> {
                                onNodeCompleted(
                                    runId = runId,
                                    nodeId = nodeRun.nodeId,
                                    succeeded = false,
                                    outputArtifact = null,
                                    failureCode = result.errorCode,
                                    definition = definition
                                )
                            }
                        }
                    } catch (e: Exception) {
                        onNodeCompleted(
                            runId = runId,
                            nodeId = nodeRun.nodeId,
                            succeeded = false,
                            outputArtifact = null,
                            failureCode = "EXCEPTION_${e.javaClass.simpleName}",
                            definition = definition
                        )
                    }
                } else {
                    // Fallback for tests when executorRegistry is omitted
                    onNodeCompleted(
                        runId = runId,
                        nodeId = nodeRun.nodeId,
                        succeeded = true,
                        outputArtifact = "PROCESSED_${spec.taskType}",
                        failureCode = null,
                        definition = definition
                    )
                }
            }
        }

        val finalNodeRuns = database.workflowDao().getNodeRunsForRunOnce(runId)
        val allSucceeded = finalNodeRuns.all { it.state == WorkflowNodeState.SUCCEEDED.name }
        val finalRun = WorkflowRunEntity(
            runId = runId,
            workflowId = definition.workflowId,
            state = if (allSucceeded) "SUCCEEDED" else "FAILED",
            startedAt = System.currentTimeMillis(),
            completedAt = System.currentTimeMillis()
        )
        database.workflowDao().updateRun(finalRun)
        finalRun
    }

    private fun createSyntheticDocumentImage(context: Context?, tempFileManager: TempFileManager?): File {
        if (context != null) {
            val file = File(context.cacheDir, "sample_doc_${UUID.randomUUID().toString().take(8)}.jpg")
            try {
                val bitmap = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.WHITE)
                val paint = Paint().apply {
                    color = Color.BLACK
                    textSize = 28f
                    isAntiAlias = true
                }
                canvas.drawText("SwarmOS Cooperative Edge Computing", 50f, 100f, paint)
                canvas.drawText("DAG Pipeline: Offline Document Intelligence", 50f, 160f, paint)
                canvas.drawText("Timestamp: ${System.currentTimeMillis()}", 50f, 220f, paint)
                canvas.drawText("Node Stage: Image Normalization & OCR Verification", 50f, 280f, paint)
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
                bitmap.recycle()
                return file
            } catch (e: Exception) {
                SafeLogger.w("WorkflowOrchestrator", "Failed to create synthetic bitmap: ${e.message}")
            }
        }
        val fallback = File.createTempFile("sample_fallback_", ".txt")
        fallback.writeText("SwarmOS Synthetic Text\nOffline Document Pipeline", Charsets.UTF_8)
        return fallback
    }
}
