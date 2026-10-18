package org.swarmos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.swarmos.data.export.ExportUtils
import org.swarmos.data.local.ResultEntity

class ExportEscapingTest {

    @Test
    fun `escapeCsvField leaves clean string unmodified`() {
        assertEquals("Invoice123", ExportUtils.escapeCsvField("Invoice123"))
    }

    @Test
    fun `escapeCsvField quotes string containing comma`() {
        assertEquals("\"Total: $12,500.00\"", ExportUtils.escapeCsvField("Total: $12,500.00"))
    }

    @Test
    fun `escapeCsvField doubles internal quotes and encloses string`() {
        // Hello "World" -> "Hello ""World"""
        assertEquals("\"Hello \"\"World\"\"\"", ExportUtils.escapeCsvField("Hello \"World\""))
    }

    @Test
    fun `escapeCsvField quotes multiline string with newlines`() {
        val multiline = "Line 1\nLine 2"
        assertEquals("\"Line 1\nLine 2\"", ExportUtils.escapeCsvField(multiline))
    }

    @Test
    fun `generateCsv formats RFC 4180 compliant document`() {
        val results = listOf(
            ResultEntity(
                resultId = "res-1",
                taskId = "task-1",
                attemptId = "att-1",
                executorVersion = "1.0",
                scriptUsed = "LATIN",
                text = "Item, Description\nWidget, Special \"Sale\"",
                inputSha256 = "hashIn",
                outputSha256 = "hashOut",
                outputSizeBytes = 120L,
                processingDurationMs = 350L,
                sourcePeerId = "peer-1",
                acceptedAt = 1729270000000L
            )
        )

        val csv = ExportUtils.generateCsv(results)
        assertTrue(csv.startsWith("ResultId,TaskId,AttemptId,ExecutorVersion"))
        assertTrue(csv.contains("\"Item, Description\nWidget, Special \"\"Sale\"\"\""))
    }
}
