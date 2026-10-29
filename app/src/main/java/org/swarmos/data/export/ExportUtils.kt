package org.swarmos.data.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import org.swarmos.data.local.ResultEntity
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportUtils {

    /**
     * Escapes a single string field according to RFC 4180 CSV specification:
     * If the string contains comma, quote, or newline, it must be enclosed in double quotes,
     * and any existing double quotes must be doubled ("").
     */
    fun escapeCsvField(field: String): String {
        val containsSpecial = field.contains(",") || field.contains("\"") || field.contains("\n") || field.contains("\r")
        if (!containsSpecial) return field
        val escaped = field.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    /**
     * Formats results into a valid RFC 4180 CSV string.
     */
    fun generateCsv(results: List<ResultEntity>): String {
        val sb = StringBuilder()
        // Header
        sb.append("ResultId,TaskId,AttemptId,ExecutorVersion,ScriptUsed,DurationMs,OutputSizeBytes,AcceptedAt,VerificationLevel,Text\n")
        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)

        for (r in results) {
            val dateStr = dateFormat.format(Date(r.acceptedAt))
            sb.append(escapeCsvField(r.resultId)).append(",")
            sb.append(escapeCsvField(r.taskId)).append(",")
            sb.append(escapeCsvField(r.attemptId)).append(",")
            sb.append(escapeCsvField(r.executorVersion)).append(",")
            sb.append(escapeCsvField(r.scriptUsed)).append(",")
            sb.append(r.processingDurationMs).append(",")
            sb.append(r.outputSizeBytes).append(",")
            sb.append(escapeCsvField(dateStr)).append(",")
            sb.append(escapeCsvField(r.verificationLevel)).append(",")
            sb.append(escapeCsvField(r.text)).append("\n")
        }
        return sb.toString()
    }

    /**
     * Formats results into a clean, human-readable plaintext document.
     */
    fun generatePlainText(results: List<ResultEntity>): String {
        val sb = StringBuilder()
        sb.append("SwarmOS Cooperative Intelligence - Exported Results\n")
        sb.append("Total Items: ${results.size}\n")
        sb.append("Export Date: ${Date()}\n")
        sb.append("=".repeat(60)).append("\n\n")

        for ((index, r) in results.withIndex()) {
            sb.append("[Item ${index + 1} of ${results.size}]\n")
            sb.append("Task ID: ${r.taskId}\n")
            sb.append("Duration: ${r.processingDurationMs} ms | Script: ${r.scriptUsed}\n")
            sb.append("-".repeat(40)).append("\n")
            sb.append(r.text).append("\n\n")
        }
        return sb.toString()
    }

    /**
     * Exports a non-sensitive benchmark reproducibility bundle in JSON format.
     * Contains execution metrics, methodology, environment metadata, but zero document text.
     */
    fun exportBenchmarkBundleJson(benchmarks: List<org.swarmos.data.local.BenchmarkRunEntity>): String {
        val json = kotlinx.serialization.json.buildJsonObject {
            put("bundleType", kotlinx.serialization.json.JsonPrimitive("SWARMOS_BENCHMARK_EXPERIMENT_BUNDLE"))
            put("exportedAt", kotlinx.serialization.json.JsonPrimitive(System.currentTimeMillis()))
            put("appVersion", kotlinx.serialization.json.JsonPrimitive("1.0.0"))
            put("protocolVersion", kotlinx.serialization.json.JsonPrimitive(1))
            put("executorVersion", kotlinx.serialization.json.JsonPrimitive("MLKit-Text-16.0.1"))
            put("containsUserContent", kotlinx.serialization.json.JsonPrimitive(false))
            put("runs", kotlinx.serialization.json.buildJsonArray {
                for (b in benchmarks) {
                    add(
                        kotlinx.serialization.json.buildJsonObject {
                            put("runId", kotlinx.serialization.json.JsonPrimitive(b.runId))
                            put("mode", kotlinx.serialization.json.JsonPrimitive(b.mode))
                            put("peerCount", kotlinx.serialization.json.JsonPrimitive(b.peerCount))
                            put("datasetCount", kotlinx.serialization.json.JsonPrimitive(b.datasetCount))
                            put("totalBytes", kotlinx.serialization.json.JsonPrimitive(b.totalBytes))
                            put("durationMs", kotlinx.serialization.json.JsonPrimitive(b.durationMs))
                            put("throughputTasksPerSec", kotlinx.serialization.json.JsonPrimitive(b.throughputTasksPerSec))
                            put("successCount", kotlinx.serialization.json.JsonPrimitive(b.successCount))
                            put("failureCount", kotlinx.serialization.json.JsonPrimitive(b.failureCount))
                            put("retryCount", kotlinx.serialization.json.JsonPrimitive(b.retryCount))
                            put("conditions", kotlinx.serialization.json.JsonPrimitive(b.conditions))
                        }
                    )
                }
            })
        }
        val format = kotlinx.serialization.json.Json { prettyPrint = true }
        return format.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), json)
    }

    /**
     * Exports a non-sensitive digital-twin simulation experiment bundle in JSON format.
     */
    fun exportSimulationBundleJson(simulations: List<org.swarmos.data.local.SimulationRunEntity>): String {
        val json = kotlinx.serialization.json.buildJsonObject {
            put("bundleType", kotlinx.serialization.json.JsonPrimitive("SWARMOS_SIMULATION_TRACE_BUNDLE"))
            put("isSimulated", kotlinx.serialization.json.JsonPrimitive(true))
            put("exportedAt", kotlinx.serialization.json.JsonPrimitive(System.currentTimeMillis()))
            put("runs", kotlinx.serialization.json.buildJsonArray {
                for (s in simulations) {
                    add(
                        kotlinx.serialization.json.buildJsonObject {
                            put("runId", kotlinx.serialization.json.JsonPrimitive(s.runId))
                            put("seed", kotlinx.serialization.json.JsonPrimitive(s.seed))
                            put("strategyName", kotlinx.serialization.json.JsonPrimitive(s.strategyName))
                            put("workerCount", kotlinx.serialization.json.JsonPrimitive(s.workerCount))
                            put("taskCount", kotlinx.serialization.json.JsonPrimitive(s.taskCount))
                            put("makespanVirtualMs", kotlinx.serialization.json.JsonPrimitive(s.makespanVirtualMs))
                            put("throughputTasksPerVirtualSec", kotlinx.serialization.json.JsonPrimitive(s.throughputTasksPerVirtualSec))
                            put("retriesCount", kotlinx.serialization.json.JsonPrimitive(s.retriesCount))
                            put("failedTasksCount", kotlinx.serialization.json.JsonPrimitive(s.failedTasksCount))
                            put("wastedWorkCount", kotlinx.serialization.json.JsonPrimitive(s.wastedWorkCount))
                        }
                    )
                }
            })
        }
        val format = kotlinx.serialization.json.Json { prettyPrint = true }
        return format.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), json)
    }

    /**
     * Writes CSV to a cache file and creates a share intent.
     */
    fun createShareIntent(context: Context, content: String, filename: String, mimeType: String): Intent {
        val exportFile = File(context.cacheDir, filename)
        FileWriter(exportFile).use { it.write(content) }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            exportFile
        )

        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
