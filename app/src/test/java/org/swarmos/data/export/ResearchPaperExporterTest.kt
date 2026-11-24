package org.swarmos.data.export

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.swarmos.data.local.BenchmarkRunEntity
import org.swarmos.data.local.SimulationRunEntity

class ResearchPaperExporterTest {

    @Test
    fun testEscapeLatexSpecialCharacters() {
        val raw = "Test_Variable with 100% accuracy & #1 score, \$5 cost"
        val escaped = ResearchPaperExporter.escapeLatex(raw)

        assertFalse(escaped.contains("Test_Variable"))
        assertTrue(escaped.contains("Test\\_Variable"))
        assertTrue(escaped.contains("100\\%"))
        assertTrue(escaped.contains("\\&"))
        assertTrue(escaped.contains("\\#1"))
        assertTrue(escaped.contains("\\$5"))
    }

    @Test
    fun testGenerateBenchmarkLatexTableSpeedup() {
        val runs = listOf(
            BenchmarkRunEntity(
                runId = "run-single-101",
                timestamp = System.currentTimeMillis(),
                mode = "SINGLE_PHONE",
                peerCount = 1,
                datasetCount = 10,
                totalBytes = 500000L,
                durationMs = 10000L,
                throughputTasksPerSec = 1.0,
                successCount = 10,
                failureCount = 0,
                retryCount = 0,
                speedupRatio = 1.0,
                conditions = "Thermal: Normal"
            ),
            BenchmarkRunEntity(
                runId = "run-swarm-102",
                timestamp = System.currentTimeMillis(),
                mode = "SWARM_CLUSTER",
                peerCount = 4,
                datasetCount = 10,
                totalBytes = 500000L,
                durationMs = 3300L,
                throughputTasksPerSec = 3.03,
                successCount = 10,
                failureCount = 0,
                retryCount = 0,
                speedupRatio = 3.03,
                conditions = "Thermal: Normal"
            )
        )

        val table = ResearchPaperExporter.generateBenchmarkLatexTable(runs)
        assertTrue(table.contains("\\begin{table}"))
        assertTrue(table.contains("\\begin{tabular}"))
        assertTrue(table.contains("\\caption{"))
        assertTrue(table.contains("run-sing"))
        assertTrue(table.contains("run-swar"))
        assertTrue(table.contains("1.00$\\times$"))
        // 10000 / 3300 = 3.03x
        assertTrue(table.contains("3.03$\\times$"))
        assertTrue(table.contains("\\end{tabular}"))
        assertTrue(table.contains("\\end{table}"))
    }

    @Test
    fun testGenerateSimulationLatexTable() {
        val sims = listOf(
            SimulationRunEntity(
                runId = "sim-fifo-1",
                seed = 42L,
                strategyName = "FIFO",
                workerCount = 5,
                taskCount = 50,
                makespanVirtualMs = 12000L,
                throughputTasksPerVirtualSec = 4.16,
                retriesCount = 2,
                failedTasksCount = 0,
                wastedWorkCount = 1
            ),
            SimulationRunEntity(
                runId = "sim-worksteal-2",
                seed = 42L,
                strategyName = "WORK_STEALING",
                workerCount = 5,
                taskCount = 50,
                makespanVirtualMs = 8500L,
                throughputTasksPerVirtualSec = 5.88,
                retriesCount = 0,
                failedTasksCount = 0,
                wastedWorkCount = 0
            )
        )

        val table = ResearchPaperExporter.generateSimulationLatexTable(sims)
        assertTrue(table.contains("\\begin{table}"))
        assertTrue(table.contains("WORK\\_STEALING"))
        assertTrue(table.contains("8500"))
        assertTrue(table.contains("5.88"))
        assertTrue(table.contains("\\end{table}"))
    }

    @Test
    fun testGenerateCompleteResearchPaperSection() {
        val paper = ResearchPaperExporter.generateCompleteResearchPaperSection(
            benchmarks = emptyList(),
            simulations = emptyList()
        )

        assertTrue(paper.contains("\\section{Empirical Evaluation}"))
        assertTrue(paper.contains("\\subsection{Experimental Setup and Testbed}"))
        assertTrue(paper.contains("\\subsection{Physical Device Benchmark Results}"))
        assertTrue(paper.contains("\\subsection{Digital Twin Simulation and Scheduling Analysis}"))
        assertTrue(paper.contains("tab:swarmos_benchmarks"))
        assertTrue(paper.contains("tab:swarmos_simulation"))
    }
}
