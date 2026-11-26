package org.swarmos.data.export

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject

/**
 * Distributed execution span for Perfetto / Chrome Trace (`ui.perfetto.dev`) visualization.
 */
data class DistributedTraceSpan(
    val name: String,
    val category: String,
    val peerAlias: String,
    val stageTrack: String,
    val startUs: Long,
    val durationUs: Long,
    val taskId: String
)

/**
 * Exports microsecond-aligned Chrome Trace / Perfetto JSON (`traceEvents` with `ph: "X"`)
 * so researchers can inspect cross-phone transfer, decode, NPU inference, and consensus
 * Gantt waterfalls directly inside Perfetto UI.
 */
object PerfettoTraceExporter {

    private val prettyJson = Json { prettyPrint = true }

    fun exportChromeTraceJson(spans: List<DistributedTraceSpan>): String {
        val peerIds = spans.map { it.peerAlias }.distinct().withIndex().associate { it.value to (it.index + 1) }
        val trackIds = spans.map { it.stageTrack }.distinct().withIndex().associate { it.value to (it.index + 1) }

        val events = buildJsonArray {
            // Process metadata per phone
            for ((alias, pid) in peerIds) {
                add(buildJsonObject {
                    put("name", JsonPrimitive("process_name"))
                    put("ph", JsonPrimitive("M"))
                    put("pid", JsonPrimitive(pid))
                    put("args", buildJsonObject { put("name", JsonPrimitive(alias)) })
                })
            }

            // Complete duration events ("X")
            for (span in spans.sortedBy { it.startUs }) {
                val pid = peerIds[span.peerAlias] ?: 1
                val tid = trackIds[span.stageTrack] ?: 1
                add(buildJsonObject {
                    put("name", JsonPrimitive(span.name))
                    put("cat", JsonPrimitive(span.category))
                    put("ph", JsonPrimitive("X"))
                    put("ts", JsonPrimitive(span.startUs))
                    put("dur", JsonPrimitive(span.durationUs.coerceAtLeast(1L)))
                    put("pid", JsonPrimitive(pid))
                    put("tid", JsonPrimitive(tid))
                    put("args", buildJsonObject {
                        put("taskId", JsonPrimitive(span.taskId))
                        put("stage", JsonPrimitive(span.stageTrack))
                    })
                })
            }
        }

        val root = buildJsonObject {
            put("traceEvents", events)
            put("displayTimeUnit", JsonPrimitive("ms"))
            put("metadata", buildJsonObject {
                put("generator", JsonPrimitive("SwarmOS-Perfetto-Exporter-1.0"))
            })
        }

        return prettyJson.encodeToString(root)
    }
}
