package org.swarmos.domain.audio

import org.swarmos.security.HashUtils
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class AudioChunk(
    val chunkIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val file: File,
    val sizeBytes: Long,
    val sha256: String
)

data class AudioTranscriptSegment(
    val chunkIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val confidence: Float = 0.95f
)

/**
 * Handles offline splitting of PCM audio recordings into bounded chunks
 * for distributed parallel transcription across nearby phones.
 */
class AudioChunker(
    private val sampleRate: Int = 16000,
    private val channels: Short = 1,
    private val bitsPerSample: Short = 16
) {
    private val bytesPerSecond = sampleRate * channels * (bitsPerSample / 8)

    /**
     * Splits a WAV file into fixed-duration chunks with proper RIFF headers.
     */
    fun splitWav(
        inputFile: File,
        chunkDurationSec: Int = 15,
        outputDir: File
    ): List<AudioChunk> {
        outputDir.mkdirs()
        val chunks = mutableListOf<AudioChunk>()
        val chunkBytes = bytesPerSecond * chunkDurationSec
        val buffer = ByteArray(chunkBytes)

        FileInputStream(inputFile).use { fis ->
            // Skip original WAV header if present (standard 44 bytes)
            if (inputFile.length() > 44) {
                fis.skip(44)
            }

            var chunkIdx = 0
            var bytesRead: Int
            while (fis.read(buffer).also { bytesRead = it } != -1) {
                if (bytesRead <= 0) break

                val chunkFile = File(outputDir, "chunk_${chunkIdx}_${System.currentTimeMillis()}.wav")
                val pcmData = buffer.copyOf(bytesRead)
                val wavHeader = createWavHeader(bytesRead)

                FileOutputStream(chunkFile).use { fos ->
                    fos.write(wavHeader)
                    fos.write(pcmData)
                }

                val startMs = (chunkIdx * chunkDurationSec * 1000L)
                val endMs = startMs + ((bytesRead.toDouble() / bytesPerSecond.toDouble()) * 1000.0).toLong()

                chunks.add(
                    AudioChunk(
                        chunkIndex = chunkIdx,
                        startMs = startMs,
                        endMs = endMs,
                        file = chunkFile,
                        sizeBytes = chunkFile.length(),
                        sha256 = HashUtils.sha256(chunkFile)
                    )
                )
                chunkIdx++
            }
        }
        return chunks
    }

    /**
     * Generates a 44-byte standard RIFF PCM WAV header.
     */
    fun createWavHeader(dataSizeBytes: Int): ByteArray {
        val totalDataLen = dataSizeBytes + 36
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = (channels * (bitsPerSample / 8)).toShort()

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray())
        header.putInt(totalDataLen)
        header.put("WAVE".toByteArray())
        header.put("fmt ".toByteArray())
        header.putInt(16) // Subchunk1Size for PCM
        header.putShort(1) // AudioFormat 1 = PCM
        header.putShort(channels)
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(blockAlign)
        header.putShort(bitsPerSample)
        header.put("data".toByteArray())
        header.putInt(dataSizeBytes)

        return header.array()
    }
}

/**
 * Chronologically aggregates transcription results from worker edge nodes.
 */
object AudioSwarmAggregator {

    fun formatTime(ms: Long): String {
        val totalSec = ms / 1000
        val minutes = totalSec / 60
        val seconds = totalSec % 60
        return "%02d:%02d".format(minutes, seconds)
    }

    /**
     * Stitches unordered worker segments into a chronologically formatted transcript.
     */
    fun stitch(segments: List<AudioTranscriptSegment>): String {
        if (segments.isEmpty()) return ""

        val sorted = segments.sortedBy { it.chunkIndex }
        val sb = StringBuilder()

        for (seg in sorted) {
            val timeRange = "[${formatTime(seg.startMs)} - ${formatTime(seg.endMs)}]"
            sb.appendLine("$timeRange ${seg.text.trim()}")
        }

        return sb.toString().trimEnd()
    }
}
