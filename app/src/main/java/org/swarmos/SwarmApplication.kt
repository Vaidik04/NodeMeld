package org.swarmos

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.swarmos.coordinator.CoordinatorEngine
import org.swarmos.data.local.PreferencesRepository
import org.swarmos.data.local.SwarmDatabase
import org.swarmos.executor.ExecutorRegistry
import org.swarmos.executor.MlKitOcrExecutor
import org.swarmos.security.SafeLogger
import org.swarmos.security.TempFileManager
import org.swarmos.transport.NearbyConnectionsTransport
import org.swarmos.worker.WorkerEngine

class SwarmApplication : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database by lazy { SwarmDatabase.getInstance(this) }
    val preferencesRepository by lazy { PreferencesRepository(this) }
    val tempFileManager by lazy { TempFileManager(this) }

    val ocrExecutor by lazy { MlKitOcrExecutor(this) }
    val qrExecutor by lazy { org.swarmos.executor.QrBarcodeExecutor(this) }
    val imgNormExecutor by lazy { org.swarmos.executor.ImageNormalizeExecutor(this) }
    val textNormExecutor by lazy { org.swarmos.executor.TextNormalizeExecutor() }
    val redactExecutor by lazy { org.swarmos.executor.PatternRedactExecutor() }
    val audioExecutor by lazy { org.swarmos.executor.AudioTranscriptionExecutor() }
    val embeddingExecutor by lazy { org.swarmos.executor.TextEmbeddingExecutor() }

    val vectorSearchEngine by lazy { org.swarmos.domain.vector.VectorSearchEngine() }
    val persistentVectorStore by lazy {
        org.swarmos.domain.vector.PersistentVectorStore(
            storageFile = java.io.File(filesDir, "swarmos_vectors.json"),
            engine = vectorSearchEngine
        ).apply { loadFromDisk() }
    }
    val swarmRagEngine by lazy { org.swarmos.domain.vector.SwarmRagEngine(vectorSearchEngine) }

    val mcpBridgeServer by lazy {
        org.swarmos.transport.McpComputeBridgeServer { toolName, args ->
            when (toolName) {
                "swarm_status" -> "Peers=${coordinatorEngine.connectedPeers.value.size}, Mode=${transport.activeMode.value}"
                "swarm_rag_search" -> {
                    val query = args["query"]?.toString()?.trim('"') ?: ""
                    val hits = swarmRagEngine.hybridLocalSearch(query, topK = 5)
                    hits.joinToString("\n") { "${it.title} (${String.format("%.3f", it.similarity)}): ${it.text.take(120)}" }
                }
                else -> "Tool $toolName acknowledged by SwarmOS MCP Bridge"
            }
        }
    }

    val executorRegistry by lazy {
        ExecutorRegistry().apply {
            register(ocrExecutor)
            register(qrExecutor)
            register(imgNormExecutor)
            register(textNormExecutor)
            register(redactExecutor)
            register(audioExecutor)
            register(embeddingExecutor)
        }
    }

    val workflowOrchestrator by lazy {
        org.swarmos.domain.workflow.WorkflowOrchestrator(
            database = database,
            context = this,
            executorRegistry = executorRegistry,
            tempFileManager = tempFileManager
        )
    }

    val digitalTwinSimulator by lazy {
        org.swarmos.domain.simulator.DigitalTwinSimulator()
    }

    val federatedEngine by lazy {
        org.swarmos.domain.federated.FederatedLearningEngine()
    }

    val benchmarkRunner by lazy {
        org.swarmos.domain.benchmark.BenchmarkRunner(this, database, ocrExecutor)
    }

    val nearbyTransport by lazy { NearbyConnectionsTransport(this) }
    val nsdTransport by lazy { org.swarmos.transport.NsdSocketTransport(this) }
    val transport by lazy { org.swarmos.transport.AdaptiveTransportRouter(nearbyTransport, nsdTransport) }
    val spatialUwbManager by lazy { org.swarmos.transport.SpatialUwbManager(this) }

    val coordinatorEngine by lazy {
        CoordinatorEngine(
            context = this,
            database = database,
            transport = transport,
            tempFileManager = tempFileManager,
            executorRegistry = executorRegistry,
            scope = appScope
        )
    }

    val workerEngine by lazy {
        WorkerEngine(
            context = this,
            transport = transport,
            tempFileManager = tempFileManager,
            executorRegistry = executorRegistry,
            scope = appScope
        )
    }

    override fun onCreate() {
        super.onCreate()
        SafeLogger.i("SwarmApplication", "app_started")

        // Startup temp file purge & seed built-in workflow definitions
        appScope.launch(Dispatchers.IO) {
            tempFileManager.purgeTemporaryFiles()
            SafeLogger.i("SwarmApplication", "startup_temp_purged")

            // Seed built-in workflow templates
            val dao = database.workflowDao()
            dao.insertDefinition(org.swarmos.domain.workflow.WorkflowTemplates.toEntity(org.swarmos.domain.workflow.WorkflowTemplates.DOCUMENT_INTELLIGENCE))
            dao.insertDefinition(org.swarmos.domain.workflow.WorkflowTemplates.toEntity(org.swarmos.domain.workflow.WorkflowTemplates.MEDIA_TRIAGE))
        }
    }
}
