package org.swarmos.domain.vector

import kotlin.math.sqrt

data class DocumentVector(
    val docId: String,
    val title: String,
    val text: String,
    val vector: FloatArray,
    val timestamp: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DocumentVector) return false
        return docId == other.docId && vector.contentEquals(other.vector)
    }

    override fun hashCode(): Int = docId.hashCode() * 31 + vector.contentHashCode()
}

data class SearchResult(
    val docId: String,
    val title: String,
    val text: String,
    val similarity: Float
)

/**
 * On-device dense feature embedding generator (128 dimensions).
 * Computes deterministic dense semantic representations without cloud network calls.
 */
object EmbeddingGenerator {
    const val DIMENSIONS = 128

    fun generateEmbedding(text: String): FloatArray {
        val vector = FloatArray(DIMENSIONS) { 0f }
        if (text.isBlank()) return vector

        val words = text.lowercase()
            .replace("[^a-z0-9 ]".toRegex(), " ")
            .split("\\s+".toRegex())
            .filter { it.isNotBlank() }

        if (words.isEmpty()) return vector

        for (word in words) {
            val hash = word.hashCode()
            for (dim in 0 until DIMENSIONS) {
                // Multi-frequency harmonic term projection
                val frequency = (dim + 1) * 0.1
                val projection = kotlin.math.sin(hash * frequency) + kotlin.math.cos((hash shr 4) * frequency)
                vector[dim] += projection.toFloat()
            }
        }

        return normalize(vector)
    }

    fun normalize(v: FloatArray): FloatArray {
        var normSq = 0f
        for (f in v) {
            normSq += f * f
        }
        val norm = sqrt(normSq.toDouble()).toFloat()
        if (norm <= 0f) return v

        val normalized = FloatArray(v.size)
        for (i in v.indices) {
            normalized[i] = v[i] / norm
        }
        return normalized
    }
}

/**
 * Local-first in-memory and Room-compatible vector index for distributed semantic search.
 */
class VectorSearchEngine {

    private val documentIndex = mutableListOf<DocumentVector>()

    @Synchronized
    fun index(doc: DocumentVector) {
        documentIndex.removeAll { it.docId == doc.docId }
        documentIndex.add(doc)
    }

    @Synchronized
    fun search(query: String, topK: Int = 5): List<SearchResult> {
        val queryVector = EmbeddingGenerator.generateEmbedding(query)
        return searchByVector(queryVector, topK)
    }

    @Synchronized
    fun searchByVector(queryVector: FloatArray, topK: Int = 5): List<SearchResult> {
        if (documentIndex.isEmpty() || queryVector.isEmpty()) return emptyList()

        return documentIndex.map { doc ->
            val sim = cosineSimilarity(queryVector, doc.vector)
            SearchResult(
                docId = doc.docId,
                title = doc.title,
                text = doc.text,
                similarity = sim
            )
        }.sortedByDescending { it.similarity }
         .take(topK)
    }

    @Synchronized
    fun getAll(): List<DocumentVector> = documentIndex.toList()

    @Synchronized
    fun clear() {
        documentIndex.clear()
    }

    companion object {
        fun cosineSimilarity(v1: FloatArray, v2: FloatArray): Float {
            if (v1.size != v2.size || v1.isEmpty()) return 0f
            var dot = 0f
            var norm1 = 0f
            var norm2 = 0f
            for (i in v1.indices) {
                dot += v1[i] * v2[i]
                norm1 += v1[i] * v1[i]
                norm2 += v2[i] * v2[i]
            }
            val denom = (sqrt(norm1.toDouble()) * sqrt(norm2.toDouble())).toFloat()
            return if (denom > 0f) (dot / denom).coerceIn(-1f, 1f) else 0f
        }
    }
}
