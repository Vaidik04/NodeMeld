package org.swarmos.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class ModelSwarmSeederTest {

    @Test
    fun testChunkedModelSeedingAndIntegrityVerification() {
        val tmpDir = createTempDirectory("model_seed").toFile()
        try {
            val sourceModel = File(tmpDir, "tiny_llm_q4.bin")
            val payload = ByteArray(1024 * 10 + 123) { (it % 251).toByte() }
            sourceModel.writeBytes(payload)

            val manifest = ModelSwarmSeeder.createManifest(
                modelId = "gemma-2b-q4",
                version = "1.0.0",
                modelFile = sourceModel,
                chunkSizeBytes = 4096
            )
            assertEquals(3, manifest.chunks.size)

            val destModel = File(tmpDir, "received_model.bin")
            val session = ModelTransferSession(manifest, destModel)
            assertEquals(listOf(0, 1, 2), session.getMissingChunkIndices())

            // Corrupt chunk 1 must be rejected
            val badChunk = ModelSwarmSeeder.readChunk(sourceModel, manifest.chunks[1]).apply {
                this[0] = (this[0].toInt() xor 0xFF).toByte()
            }
            assertFalse(session.acceptChunk(1, badChunk))
            assertEquals(listOf(0, 1, 2), session.getMissingChunkIndices())

            // Transfer out-of-order (2, 0, 1)
            for (idx in listOf(2, 0, 1)) {
                val chunkBytes = ModelSwarmSeeder.readChunk(sourceModel, manifest.chunks[idx])
                assertTrue(session.acceptChunk(idx, chunkBytes))
            }

            assertTrue(session.getMissingChunkIndices().isEmpty())
            assertTrue(session.isCompleteAndVerified())
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
