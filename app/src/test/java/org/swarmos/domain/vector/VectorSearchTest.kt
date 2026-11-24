package org.swarmos.domain.vector

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.swarmos.executor.ExecutorResult
import org.swarmos.executor.TextEmbeddingExecutor
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

class VectorSearchTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `embedding generator produces normalized 128 dimensional vectors`() {
        val text = "Hospital medical discharge receipt and pharmaceutical prescription"
        val vector = EmbeddingGenerator.generateEmbedding(text)

        assertEquals(EmbeddingGenerator.DIMENSIONS, vector.size)

        // Verify Euclidean unit norm: ||v|| ~ 1.0
        var normSq = 0f
        for (f in vector) {
            normSq += f * f
        }
        val norm = sqrt(normSq.toDouble()).toFloat()
        assertTrue("Norm should be approximately 1.0, was $norm", abs(norm - 1.0f) < 0.001f)
    }

    @Test
    fun `identical texts produce identical cosine similarity of 1`() {
        val text = "SwarmOS distributed edge computing architecture"
        val v1 = EmbeddingGenerator.generateEmbedding(text)
        val v2 = EmbeddingGenerator.generateEmbedding(text)

        val similarity = VectorSearchEngine.cosineSimilarity(v1, v2)
        assertTrue("Similarity should be ~1.0, was $similarity", abs(similarity - 1.0f) < 0.001f)
    }

    @Test
    fun `semantically related texts have higher similarity than unrelated texts`() {
        val vMedical1 = EmbeddingGenerator.generateEmbedding("Doctor prescription hospital patient treatment")
        val vMedical2 = EmbeddingGenerator.generateEmbedding("Hospital treatment patient clinic physician")
        val vFinancial = EmbeddingGenerator.generateEmbedding("Invoice payment bank transaction tax deduction")

        val simRelated = VectorSearchEngine.cosineSimilarity(vMedical1, vMedical2)
        val simUnrelated = VectorSearchEngine.cosineSimilarity(vMedical1, vFinancial)

        assertTrue(
            "Related similarity ($simRelated) should be greater than unrelated ($simUnrelated)",
            simRelated > simUnrelated
        )
    }

    @Test
    fun `vector search engine indexes and retrieves top-k results`() {
        val engine = VectorSearchEngine()

        val doc1 = DocumentVector(
            docId = "doc-1",
            title = "Hospital Invoice",
            text = "Clinic invoice for medical treatment and antibiotics",
            vector = EmbeddingGenerator.generateEmbedding("Clinic invoice for medical treatment and antibiotics")
        )

        val doc2 = DocumentVector(
            docId = "doc-2",
            title = "Hardware Datasheet",
            text = "Snapdragon NPU specs and Bluetooth low energy radio",
            vector = EmbeddingGenerator.generateEmbedding("Snapdragon NPU specs and Bluetooth low energy radio")
        )

        val doc3 = DocumentVector(
            docId = "doc-3",
            title = "Pharmacy Bill",
            text = "Pharmacy prescription medicine receipt",
            vector = EmbeddingGenerator.generateEmbedding("Pharmacy prescription medicine receipt")
        )

        engine.index(doc1)
        engine.index(doc2)
        engine.index(doc3)

        val results = engine.search(query = "Medical clinic pharmacy medicine", topK = 2)

        assertEquals(2, results.size)
        // Top results should be medical docs, not the hardware datasheet
        val topIds = results.map { it.docId }
        assertTrue(topIds.contains("doc-1") || topIds.contains("doc-3"))
        assertTrue(results[0].similarity > results[1].similarity || results[0].similarity == results[1].similarity)
    }

    @Test
    fun `text embedding executor outputs valid json vector string`() = runBlocking {
        val executor = TextEmbeddingExecutor()
        val inputFile = tempFolder.newFile("sample_text.txt")
        inputFile.writeText("Decentralized peer-to-peer cooperative swarm computing.")

        val result = executor.execute(
            taskId = "embed-task-1",
            attemptId = "attempt-1",
            inputFile = inputFile,
            onProgress = {}
        )

        assertTrue(result is ExecutorResult.Success)
        val success = result as ExecutorResult.Success
        assertEquals("embed-task-1", success.taskId)
        assertTrue(success.text.startsWith("["))
        assertTrue(success.text.endsWith("]"))
        assertEquals(64, success.outputSha256.length)
    }
}
