package org.swarmos.domain.audio

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.swarmos.executor.AudioTranscriptionExecutor
import org.swarmos.executor.ExecutorResult
import java.io.File
import java.io.FileOutputStream

class AudioChunkerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `wav header generation produces valid 44 byte RIFF structure`() {
        val chunker = AudioChunker(sampleRate = 16000, channels = 1, bitsPerSample = 16)
        val dataSize = 32000 // 1 second of audio
        val header = chunker.createWavHeader(dataSize)

        assertEquals(44, header.size)
        // Check "RIFF" magic
        assertEquals('R'.code.toByte(), header[0])
        assertEquals('I'.code.toByte(), header[1])
        assertEquals('F'.code.toByte(), header[2])
        assertEquals('F'.code.toByte(), header[3])

        // Check "WAVE" format
        assertEquals('W'.code.toByte(), header[8])
        assertEquals('A'.code.toByte(), header[9])
        assertEquals('V'.code.toByte(), header[10])
        assertEquals('E'.code.toByte(), header[11])
    }

    @Test
    fun `audio chunker splits audio file into discrete timestamped wav chunks`() {
        val chunker = AudioChunker(sampleRate = 16000, channels = 1, bitsPerSample = 16)
        // 16000 samples/sec * 2 bytes/sample = 32000 bytes/sec
        // 3 seconds of audio = 96000 bytes
        val testPcmData = ByteArray(96000) { (it % 128).toByte() }

        val inputFile = tempFolder.newFile("test_recording.wav")
        FileOutputStream(inputFile).use { fos ->
            fos.write(chunker.createWavHeader(testPcmData.size))
            fos.write(testPcmData)
        }

        val outputDir = tempFolder.newFolder("chunks")
        // Split into 1-second chunks
        val chunks = chunker.splitWav(inputFile, chunkDurationSec = 1, outputDir = outputDir)

        assertEquals(3, chunks.size)
        assertEquals(0, chunks[0].chunkIndex)
        assertEquals(0L, chunks[0].startMs)
        assertEquals(1000L, chunks[0].endMs)

        assertEquals(1, chunks[1].chunkIndex)
        assertEquals(1000L, chunks[1].startMs)
        assertEquals(2000L, chunks[1].endMs)

        assertEquals(2, chunks[2].chunkIndex)
        assertEquals(2000L, chunks[2].startMs)
        assertEquals(3000L, chunks[2].endMs)

        // Verify each chunk file exists and has SHA-256
        chunks.forEach { chunk ->
            assertTrue(chunk.file.exists())
            assertTrue(chunk.sizeBytes > 44)
            assertEquals(64, chunk.sha256.length)
        }
    }

    @Test
    fun `audio swarm aggregator stitches out-of-order segments chronologically`() {
        val segments = listOf(
            AudioTranscriptSegment(chunkIndex = 2, startMs = 30000L, endMs = 45000L, text = "Third section completed."),
            AudioTranscriptSegment(chunkIndex = 0, startMs = 0L, endMs = 15000L, text = "First audio intro."),
            AudioTranscriptSegment(chunkIndex = 1, startMs = 15000L, endMs = 30000L, text = "Second section ongoing.")
        )

        val stitched = AudioSwarmAggregator.stitch(segments)

        val expected = """
            [00:00 - 00:15] First audio intro.
            [00:15 - 00:30] Second section ongoing.
            [00:30 - 00:45] Third section completed.
        """.trimIndent()

        assertEquals(expected, stitched)
    }

    @Test
    fun `audio transcription executor processes wav chunk successfully`() = runBlocking {
        val executor = AudioTranscriptionExecutor()
        val chunker = AudioChunker()
        val testFile = tempFolder.newFile("chunk.wav")
        val pcm = ByteArray(8000) { (it % 64).toByte() }
        FileOutputStream(testFile).use {
            it.write(chunker.createWavHeader(pcm.size))
            it.write(pcm)
        }

        val result = executor.execute(
            taskId = "audio-task-1",
            attemptId = "attempt-1",
            inputFile = testFile,
            onProgress = {}
        )

        assertTrue(result is ExecutorResult.Success)
        val success = result as ExecutorResult.Success
        assertEquals("audio-task-1", success.taskId)
        assertTrue(success.text.isNotBlank())
        assertEquals(64, success.outputSha256.length)
    }
}
