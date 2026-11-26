package org.swarmos.domain.vector

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.ln

@Serializable
data class PersistedVectorRecord(
    val docId: String,
    val title: String,
    val text: String,
    val vector: List<Float>,
    val timestamp: Long
)

/**
 * File-backed persistent vector store so semantic document indexes survive app restarts
 * under strict offline isolation.
 */
class PersistentVectorStore(
    private val storageFile: File,
    private val engine: VectorSearchEngine = VectorSearchEngine()
) {
    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun loadFromDisk() {
        if (!storageFile.exists()) return
        try {
            val raw = storageFile.readText(Charsets.UTF_8)
            val records = json.decodeFromString<List<PersistedVectorRecord>>(raw)
            engine.clear()
            for (r in records) {
                engine.index(
                    DocumentVector(
                        docId = r.docId,
                        title = r.title,
                        text = r.text,
                        vector = r.vector.toFloatArray(),
                        timestamp = r.timestamp
                    )
                )
            }
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun indexAndPersist(docId: String, title: String, text: String) {
        val vec = EmbeddingGenerator.generateEmbedding(text)
        engine.index(DocumentVector(docId, title, text, vec))
        saveToDisk()
    }

    @Synchronized
    fun saveToDisk() {
        storageFile.parentFile?.mkdirs()
        val records = engine.getAll().map {
            PersistedVectorRecord(
                docId = it.docId,
                title = it.title,
                text = it.text,
                vector = it.vector.toList(),
                timestamp = it.timestamp
            )
        }
        storageFile.writeText(json.encodeToString(records), Charsets.UTF_8)
    }

    fun getEngine(): VectorSearchEngine = engine
}

data class PeerRagSnippet(
    val peerId: String,
    val peerAlias: String,
    val docId: String,
    val title: String,
    val snippet: String,
    val score: Float
)

data class SwarmRagAnswer(
    val query: String,
    val synthesizedSummary: String,
    val citations: List<PeerRagSnippet>,
    val participatingPeers: Int
)

/**
 * Distributed Private Federated RAG (Retrieval-Augmented Generation) Engine.
 * Combines BM25-lite lexical scoring + Dense Cosine Vector Search via Reciprocal Rank Fusion (RRF),
 * then merges top-k snippets returned by independent swarm peers without centralizing raw files.
 */
class SwarmRagEngine(
    private val localEngine: VectorSearchEngine
) {
    companion object {
        private const val RRF_K = 60.0f
    }

    /**
     * Hybrid search combining dense cosine similarity and BM25-inspired term overlap via RRF.
     */
    fun hybridLocalSearch(query: String, topK: Int = 5): List<SearchResult> {
        val docs = localEngine.getAll()
        if (docs.isEmpty() || query.isBlank()) return emptyList()

        val denseRanked = localEngine.search(query, topK = docs.size)
        val denseRanks = denseRanked.withIndex().associate { it.value.docId to (it.index + 1) }

        val queryTerms = tokenize(query)
        val lexicalScores = docs.map { doc ->
            doc to bm25LiteScore(queryTerms, tokenize(doc.text + " " + doc.title))
        }.sortedByDescending { it.second }
        val lexicalRanks = lexicalScores.withIndex().associate { it.value.first.docId to (it.index + 1) }

        return docs.map { doc ->
            val rDense = denseRanks[doc.docId] ?: (docs.size + 1)
            val rLex = lexicalRanks[doc.docId] ?: (docs.size + 1)
            val rrf = (1.0f / (RRF_K + rDense)) + (1.0f / (RRF_K + rLex))
            SearchResult(
                docId = doc.docId,
                title = doc.title,
                text = doc.text,
                similarity = rrf
            )
        }.sortedByDescending { it.similarity }
            .take(topK)
    }

    /**
     * Merges private search snippets returned by multiple peers into a cited Swarm RAG answer.
     */
    fun mergePeerRagResponses(
        query: String,
        peerSnippets: List<PeerRagSnippet>,
        topK: Int = 5
    ): SwarmRagAnswer {
        if (peerSnippets.isEmpty()) {
            return SwarmRagAnswer(
                query = query,
                synthesizedSummary = "No matching records found across the connected swarm.",
                citations = emptyList(),
                participatingPeers = 0
            )
        }

        // Deduplicate by (title + snippet prefix) keeping highest-scored instance
        val deduped = peerSnippets
            .sortedByDescending { it.score }
            .distinctBy { "${it.title}:${it.snippet.take(64)}" }
            .take(topK)

        val peerCount = deduped.map { it.peerId }.distinct().size
        val summaryLines = deduped.mapIndexed { idx, s ->
            "[${idx + 1}] (${s.peerAlias} / ${s.title}): ${s.snippet.take(180).trim()}"
        }

        return SwarmRagAnswer(
            query = query,
            synthesizedSummary = "Synthesized from $peerCount peer(s) for \"$query\":\n" + summaryLines.joinToString("\n"),
            citations = deduped,
            participatingPeers = peerCount
        )
    }

    private fun tokenize(text: String): List<String> =
        text.lowercase()
            .replace("[^a-z0-9 ]".toRegex(), " ")
            .split("\\s+".toRegex())
            .filter { it.length > 1 }

    private fun bm25LiteScore(queryTerms: List<String>, docTerms: List<String>): Float {
        if (queryTerms.isEmpty() || docTerms.isEmpty()) return 0f
        val tfMap = docTerms.groupingBy { it }.eachCount()
        val k1 = 1.5f
        val docLenNorm = docTerms.size / 50.0f
        var score = 0f
        for (term in queryTerms.distinct()) {
            val tf = tfMap[term]?.toFloat() ?: 0f
            if (tf > 0f) {
                val numerator = tf * (k1 + 1f)
                val denom = tf + k1 * (0.25f + 0.75f * docLenNorm)
                score += (numerator / denom) * ln(2.0f + 1.0f)
            }
        }
        return score
    }
}
