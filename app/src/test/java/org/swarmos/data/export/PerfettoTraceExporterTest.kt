package org.swarmos.data.export

import org.junit.Assert.assertTrue
import org.junit.Test

class PerfettoTraceExporterTest {

    @Test
    fun testExportChromeTraceJsonStructure() {
        val spans = listOf(
            DistributedTraceSpan("Transfer:doc1", "network", "Pixel-Coord", "Transfer", 1000L, 4500L, "t-1"),
            DistributedTraceSpan("OCR:doc1", "ml_inference", "Pixel-Worker-1", "Inference", 6000L, 800_000L, "t-1")
        )

        val traceJson = PerfettoTraceExporter.exportChromeTraceJson(spans)
        assertTrue(traceJson.contains("\"traceEvents\""))
        assertTrue(traceJson.contains("\"process_name\""))
        assertTrue(traceJson.contains("Pixel-Coord"))
        assertTrue(traceJson.contains("Pixel-Worker-1"))
        assertTrue(traceJson.contains("\"ph\": \"X\""))
        assertTrue(traceJson.contains("SwarmOS-Perfetto-Exporter-1.0"))
    }
}
