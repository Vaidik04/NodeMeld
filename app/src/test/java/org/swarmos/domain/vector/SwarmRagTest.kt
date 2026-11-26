package org.swarmos.domain.vector

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class SwarmRagTest {

    @Test
    fun testHybridSearchRanksExactAndSemanticMatchFirst() {
        val engine = VectorSearchEngine()
        engine.index(DocumentVector("d1", "Invoice-101", "Total amount due 450 USD for server rack", EmbeddingGenerator.generateEmbedding("Total amount due 450 USD for server rack")))
        engine.index(DocumentVector("d2", "Recipe-02", "Fresh tomato basil pasta olive oil", EmbeddingGenerator.generateEmbedding("Fresh tomato basil pasta olive oil")))

        val rag = SwarmRagEngine(engine)
        val results = rag.hybridLocalSearch("server invoice amount", topK = 2)

        assertEquals(2, results.size)
        assertEquals("d1", results.first().docId)
        assertTrue(results.first().similarity > results.last().similarity)
    }

    @Test
    fun testPersistentVectorStoreRoundTrip() {
        val tmpDir = createTempDirectory("vec_test").toFile()
        val storeFile = File(tmpDir, "vectors.json")
        try {
            val store1 = PersistentVectorStore(storeFile)
            store1.indexAndPersist("doc-a", "Manual", "Emergency radio frequency 146.52 MHz")

            val store2 = PersistentVectorStore(storeFile)
            store2.loadFromDisk()
            val hits = store2.getEngine().search("emergency radio frequency", topK = 1)
            assertEquals(1, hits.size)
            assertEquals("doc-a", hits.first().docId)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun testMergePeerRagResponsesDeduplicatesAndCites() {
        val rag = SwarmRagEngine(VectorSearchEngine())
        val snippets = listOf(
            PeerRagSnippet("p1", "Pixel-A", "d1", "LogA", "Thermal shutdown at 48C", 0.92f),
            PeerRagSnippet("p2", "Pixel-B", "d1", "LogA", "Thermal shutdown at 48C", 0.85f),
            PeerRagSnippet("p2", "Pixel-B", "d2", "LogB", "Battery current spike 2.1A", 0.78f)
        )

        val answer = rag.mergePeerRagResponses("thermal shutdown", snippets, topK = 5)
        assertEquals(2, answer.citations.size)
        assertEquals(2, answer.participatingPeers)
        assertTrue(answer.synthesizedSummary.contains("Pixel-A"))
        assertTrue(answer.synthesizedSummary.contains("Pixel-B"))
    }
}
