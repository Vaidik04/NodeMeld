package org.swarmos.domain.benchmark

data class OcrAccuracyResult(
    val hasGroundTruth: Boolean,
    val characterErrorRate: Double?, // CER = (S + D + I) / N
    val wordErrorRate: Double?,      // WER = (S_w + D_w + I_w) / N_w
    val referenceCharCount: Int,
    val hypothesisCharCount: Int,
    val referenceWordCount: Int,
    val hypothesisWordCount: Int,
    val note: String
)

/**
 * Standard Levenshtein-based OCR Quality Metrics Calculator.
 * Measures Character Error Rate (CER) and Word Error Rate (WER) against ground-truth text.
 */
object OcrQualityMetrics {

    /**
     * Standardized ground truth for the synthetic test document rendered by BenchmarkRunner.
     */
    const val SYNTHETIC_BENCHMARK_GROUND_TRUTH = """SWARMOS COOPERATIVE INTELLIGENCE BENCHMARK
Document ID: SYNTH-2026-OCT
Test Specification: Standardized On-Device OCR Execution
Section 1: Distributed Mesh Computing across Nearby Android Phones
Section 2: High throughput peer-to-peer wireless data transfer
Section 3: Cryptographic integrity validation with SHA-256
Invoice Number: #98421 - Total Amount: $4,580.00 USD
Status: Approved by NodeMeld System Coordinator"""

    /**
     * Computes Character Error Rate (CER) = LevenshteinDistance(ref, hyp) / length(ref)
     */
    fun calculateCer(reference: String, hypothesis: String): Double {
        val cleanRef = reference.trim()
        val cleanHyp = hypothesis.trim()
        if (cleanRef.isEmpty()) return if (cleanHyp.isEmpty()) 0.0 else 1.0

        val distance = levenshteinDistance(cleanRef, cleanHyp)
        return distance.toDouble() / cleanRef.length.toDouble()
    }

    /**
     * Computes Word Error Rate (WER) = WordLevenshteinDistance(ref, hyp) / wordCount(ref)
     */
    fun calculateWer(reference: String, hypothesis: String): Double {
        val refWords = reference.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
        val hypWords = hypothesis.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }

        if (refWords.isEmpty()) return if (hypWords.isEmpty()) 0.0 else 1.0

        val distance = wordLevenshteinDistance(refWords, hypWords)
        return distance.toDouble() / refWords.size.toDouble()
    }

    /**
     * Evaluates accuracy. If ground truth is provided, calculates CER/WER.
     * If no ground truth is available, returns an honest result without fabricating accuracy.
     */
    fun evaluate(reference: String?, hypothesis: String): OcrAccuracyResult {
        if (reference.isNullOrBlank()) {
            return OcrAccuracyResult(
                hasGroundTruth = false,
                characterErrorRate = null,
                wordErrorRate = null,
                referenceCharCount = 0,
                hypothesisCharCount = hypothesis.length,
                referenceWordCount = 0,
                hypothesisWordCount = hypothesis.split("\\s+".toRegex()).count { it.isNotBlank() },
                note = "No ground-truth reference provided. Accuracy metrics omitted per NodeMeld research protocol."
            )
        }

        val cer = calculateCer(reference, hypothesis)
        val wer = calculateWer(reference, hypothesis)
        val refWords = reference.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
        val hypWords = hypothesis.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }

        return OcrAccuracyResult(
            hasGroundTruth = true,
            characterErrorRate = String.format(java.util.Locale.US, "%.4f", cer).toDouble(),
            wordErrorRate = String.format(java.util.Locale.US, "%.4f", wer).toDouble(),
            referenceCharCount = reference.length,
            hypothesisCharCount = hypothesis.length,
            referenceWordCount = refWords.size,
            hypothesisWordCount = hypWords.size,
            note = "Measured against ground-truth pack."
        )
    }

    private fun levenshteinDistance(s1: String, s2: String): Int {
        val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }

        for (i in 0..s1.length) dp[i][0] = i
        for (j in 0..s2.length) dp[0][j] = j

        for (i in 1..s1.length) {
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,      // deletion
                    dp[i][j - 1] + 1,      // insertion
                    dp[i - 1][j - 1] + cost // substitution
                )
            }
        }
        return dp[s1.length][s2.length]
    }

    private fun wordLevenshteinDistance(w1: List<String>, w2: List<String>): Int {
        val dp = Array(w1.size + 1) { IntArray(w2.size + 1) }

        for (i in 0..w1.size) dp[i][0] = i
        for (j in 0..w2.size) dp[0][j] = j

        for (i in 1..w1.size) {
            for (j in 1..w2.size) {
                val cost = if (w1[i - 1] == w2[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[w1.size][w2.size]
    }
}

