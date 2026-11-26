package org.swarmos.domain.model

import kotlinx.serialization.Serializable
import org.swarmos.security.HashUtils
import java.io.File
import java.io.RandomAccessFile

@Serializable
data class ModelChunkMeta(
    val index: Int,
    val offsetBytes: Long,
    val sizeBytes: Int,
    val sha256: String
)

@Serializable
data class ModelManifest(
    val modelId: String,
    val version: String,
    val totalBytes: Long,
    val rootSha256: String,
    val chunkSizeBytes: Int,
    val chunks: List<ModelChunkMeta>
)

/**
 * Peer-to-Peer Content-Addressed Model Seeder ("Model BitTorrent").
 * Splits large on-device AI models (.gguf / .tflite / .bin) into SHA-256 verified chunks
 * so one phone can seed offline models across the swarm with resume-on-disconnect support.
 */
object ModelSwarmSeeder {

    const val DEFAULT_CHUNK_SIZE = 256 * 1024 // 256 KiB

    fun createManifest(
        modelId: String,
        version: String,
        modelFile: File,
        chunkSizeBytes: Int = DEFAULT_CHUNK_SIZE
    ): ModelManifest {
        require(modelFile.exists() && modelFile.isFile) { "Model file not found: ${modelFile.path}" }
        require(chunkSizeBytes > 0) { "Chunk size must be positive" }

        val totalBytes = modelFile.length()
        val rootHash = HashUtils.sha256(modelFile)
        val chunks = mutableListOf<ModelChunkMeta>()

        modelFile.inputStream().use { input ->
            val buffer = ByteArray(chunkSizeBytes)
            var index = 0
            var offset = 0L
            while (true) {
                val bytesRead = readFullyUpTo(input, buffer)
                if (bytesRead <= 0) break
                val slice = if (bytesRead == buffer.size) buffer else buffer.copyOf(bytesRead)
                val chunkHash = HashUtils.sha256(slice)
                chunks.add(
                    ModelChunkMeta(
                        index = index,
                        offsetBytes = offset,
                        sizeBytes = bytesRead,
                        sha256 = chunkHash
                    )
                )
                offset += bytesRead
                index++
            }
        }

        return ModelManifest(
            modelId = modelId,
            version = version,
            totalBytes = totalBytes,
            rootSha256 = rootHash,
            chunkSizeBytes = chunkSizeBytes,
            chunks = chunks
        )
    }

    fun readChunk(modelFile: File, meta: ModelChunkMeta): ByteArray {
        RandomAccessFile(modelFile, "r").use { raf ->
            raf.seek(meta.offsetBytes)
            val data = ByteArray(meta.sizeBytes)
            raf.readFully(data)
            return data
        }
    }

    private fun readFullyUpTo(input: java.io.InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val read = input.read(buffer, total, buffer.size - total)
            if (read == -1) break
            total += read
        }
        return total
    }
}

/**
 * Tracks incoming content-addressed chunks on a receiving worker phone and verifies integrity.
 */
class ModelTransferSession(
    val manifest: ModelManifest,
    private val targetFile: File
) {
    private val verifiedChunks = mutableSetOf<Int>()

    @Synchronized
    fun acceptChunk(chunkIndex: Int, data: ByteArray): Boolean {
        val meta = manifest.chunks.getOrNull(chunkIndex) ?: return false
        if (data.size != meta.sizeBytes) return false
        if (HashUtils.sha256(data) != meta.sha256) return false

        targetFile.parentFile?.mkdirs()
        RandomAccessFile(targetFile, "rw").use { raf ->
            raf.seek(meta.offsetBytes)
            raf.write(data)
        }
        verifiedChunks.add(chunkIndex)
        return true
    }

    @Synchronized
    fun getMissingChunkIndices(): List<Int> =
        manifest.chunks.map { it.index }.filter { it !in verifiedChunks }

    @Synchronized
    fun progressFraction(): Float {
        if (manifest.chunks.isEmpty()) return 1f
        return verifiedChunks.size.toFloat() / manifest.chunks.size.toFloat()
    }

    @Synchronized
    fun isCompleteAndVerified(): Boolean {
        if (verifiedChunks.size != manifest.chunks.size) return false
        return targetFile.exists() && HashUtils.sha256(targetFile) == manifest.rootSha256
    }
}
