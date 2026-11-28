package org.swarmos.domain.benchmark

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.swarmos.data.local.BenchmarkRunEntity
import org.swarmos.data.local.SwarmDatabase
import org.swarmos.domain.scheduler.EnergyProfiler
import org.swarmos.domain.scheduler.HardwareTelemetryCollector
import org.swarmos.executor.ExecutorResult
import org.swarmos.executor.MlKitOcrExecutor
import org.swarmos.security.SafeLogger
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class BenchmarkRunner(
    private val context: Context,
    private val database: SwarmDatabase,
    private val ocrExecutor: MlKitOcrExecutor,
    private val telemetryCollector: HardwareTelemetryCollector = HardwareTelemetryCollector(context)
) {
    /**
     * Executes an on-device OCR benchmark using a standardized synthetic document.
     */
    suspend fun runStandardBenchmark(peerCount: Int = 1): BenchmarkRunEntity = withContext(Dispatchers.IO) {
        val runId = UUID.randomUUID().toString()
        val tempTestFile = createSyntheticDocumentImage()

        try {
            val startTime = System.currentTimeMillis()

            // Run real bundled ML Kit OCR on the synthetic document
            val result = ocrExecutor.execute(
                taskId = "bench-$runId",
                attemptId = "bench-att-$runId",
                inputFile = tempTestFile,
                onProgress = {}
            )

            val elapsedMs = System.currentTimeMillis() - startTime
            val datasetBytes = tempTestFile.length()

            val batteryMetrics = telemetryCollector.readBatterySnapshot()
            val thermalState = telemetryCollector.readThermalState()
            val watts = EnergyProfiler.computePowerWatts(batteryMetrics.voltageMv, batteryMetrics.currentMicroAmps)
            val joules = EnergyProfiler.computeEnergyJoules(watts, elapsedMs)

            val success = result is ExecutorResult.Success
            val durationMs = if (result is ExecutorResult.Success) result.durationMs else elapsedMs
            val throughput = BenchmarkCalculator.calculateThroughput(if (success) 1 else 0, durationMs)

            val accuracy = if (result is ExecutorResult.Success) {
                OcrQualityMetrics.evaluate(OcrQualityMetrics.SYNTHETIC_BENCHMARK_GROUND_TRUTH, result.text)
            } else null

            val accuracyDetail = if (accuracy?.characterErrorRate != null) {
                " | CER: ${accuracy.characterErrorRate}, WER: ${accuracy.wordErrorRate}"
            } else ""
            val energyDetail = String.format(
                java.util.Locale.US,
                " | Thermal: %s, Bat: %d%%, Est: %.2f J",
                thermalState.name,
                batteryMetrics.batteryPct,
                joules
            )

            val benchmarkEntity = BenchmarkRunEntity(
                runId = runId,
                timestamp = System.currentTimeMillis(),
                mode = if (peerCount > 1) "SWARM" else "BASELINE",
                datasetCount = 1,
                totalBytes = datasetBytes,
                peerCount = peerCount,
                durationMs = durationMs,
                successCount = if (success) 1 else 0,
                failureCount = if (success) 0 else 1,
                retryCount = 0,
                speedupRatio = if (peerCount > 1) 1.0 else null,
                throughputTasksPerSec = throughput,
                conditions = "Bundled ML Kit OCR (1000x800 offline)$accuracyDetail$energyDetail"
            )

            database.benchmarkDao().insertBenchmark(benchmarkEntity)
            SafeLogger.i("BenchmarkRunner", "benchmark_completed", "runId=$runId, duration=${durationMs}ms, throughput=$throughput")

            benchmarkEntity
        } finally {
            tempTestFile.delete()
        }
    }

    private fun createSyntheticDocumentImage(): File {
        val width = 1000
        val height = 800
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // White background
        canvas.drawColor(Color.WHITE)

        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 28f
            isAntiAlias = true
        }

        // Render standardized document text
        canvas.drawText("SWARMOS COOPERATIVE INTELLIGENCE BENCHMARK", 50f, 80f, paint)
        canvas.drawText("Document ID: SYNTH-2026-OCT", 50f, 130f, paint)
        canvas.drawText("Test Specification: Standardized On-Device OCR Execution", 50f, 180f, paint)
        canvas.drawText("Section 1: Distributed Mesh Computing across Nearby Android Phones", 50f, 230f, paint)
        canvas.drawText("Section 2: High throughput peer-to-peer wireless data transfer", 50f, 280f, paint)
        canvas.drawText("Section 3: Cryptographic integrity validation with SHA-256", 50f, 330f, paint)
        canvas.drawText("Invoice Number: #98421 - Total Amount: $4,580.00 USD", 50f, 380f, paint)
        canvas.drawText("Status: Approved by NodeMeld System Coordinator", 50f, 430f, paint)

        val file = File(context.cacheDir, "benchmark_synth_${UUID.randomUUID()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        bitmap.recycle()
        return file
    }
}
