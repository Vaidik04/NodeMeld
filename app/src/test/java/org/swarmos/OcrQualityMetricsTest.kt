package org.swarmos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.swarmos.domain.benchmark.OcrQualityMetrics

class OcrQualityMetricsTest {

    @Test
    fun `identical reference and hypothesis returns zero error rate`() {
        val text = "NodeMeld Cooperative Edge Computing"
        val cer = OcrQualityMetrics.calculateCer(text, text)
        val wer = OcrQualityMetrics.calculateWer(text, text)

        assertEquals(0.0, cer, 0.0001)
        assertEquals(0.0, wer, 0.0001)
    }

    @Test
    fun `CER measures character substitution correctly`() {
        val ref = "ABCDEFGHIJ" // 10 chars
        val hyp = "ABXDEFGHIJ" // 1 substitution at index 2

        val cer = OcrQualityMetrics.calculateCer(ref, hyp)
        assertEquals(0.1, cer, 0.0001) // 1 error / 10 chars = 0.10
    }

    @Test
    fun `WER measures word substitution correctly`() {
        val ref = "The quick brown fox" // 4 words
        val hyp = "The slow brown fox"  // 1 word changed

        val wer = OcrQualityMetrics.calculateWer(ref, hyp)
        assertEquals(0.25, wer, 0.0001) // 1 error / 4 words = 0.25
    }

    @Test
    fun `empty reference against empty hypothesis returns zero`() {
        assertEquals(0.0, OcrQualityMetrics.calculateCer("", ""), 0.0001)
        assertEquals(0.0, OcrQualityMetrics.calculateWer("", ""), 0.0001)
    }

    @Test
    fun `evaluate without ground truth honestly omits accuracy score without fabrication`() {
        val hypothesis = "Some extracted OCR document text without ground truth"
        val result = OcrQualityMetrics.evaluate(reference = null, hypothesis = hypothesis)

        assertFalse("Must not claim ground truth exists when none was provided", result.hasGroundTruth)
        assertNull("CER must not be fabricated", result.characterErrorRate)
        assertNull("WER must not be fabricated", result.wordErrorRate)
        assertTrue(result.note.contains("omitted per NodeMeld research protocol"))
    }

    @Test
    fun `evaluate against synthetic ground truth calculates real CER and WER`() {
        val ref = OcrQualityMetrics.SYNTHETIC_BENCHMARK_GROUND_TRUTH
        // Hypothesis with a slight typo in the invoice amount
        val hyp = ref.replace("$4,580.00", "$4,580.0O")

        val result = OcrQualityMetrics.evaluate(ref, hyp)
        assertTrue(result.hasGroundTruth)
        assertTrue("CER should reflect single char substitution", result.characterErrorRate!! > 0.0)
        assertTrue("CER should be very small (< 0.02)", result.characterErrorRate!! < 0.02)
        assertTrue(result.wordErrorRate!! > 0.0)
    }
}

