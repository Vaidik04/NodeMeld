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

    val executorRegistry by lazy {
        ExecutorRegistry().apply {
            register(ocrExecutor)
        }
    }

    val benchmarkRunner by lazy {
        org.swarmos.domain.benchmark.BenchmarkRunner(this, database, ocrExecutor)
    }

    val transport by lazy { NearbyConnectionsTransport(this) }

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

        // Startup temp file purge
        appScope.launch(Dispatchers.IO) {
            tempFileManager.purgeTemporaryFiles()
            SafeLogger.i("SwarmApplication", "startup_temp_purged")
        }
    }
}
