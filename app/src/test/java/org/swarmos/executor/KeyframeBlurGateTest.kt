package org.swarmos.executor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyframeBlurGateTest {

    @Test
    fun testBlurryUniformFrameRejectedAndSharpEdgeFrameAccepted() {
        val width = 16
        val height = 16
        // Uniform flat grayscale -> zero Laplacian variance (blurry)
        val flatFrame = ByteArray(width * height) { 128.toByte() }
        val flatEval = KeyframeBlurGate.evaluateFrame(flatFrame, null, width, height)
        assertFalse(flatEval.shouldDispatch)

        // High-contrast checkerboard -> high Laplacian variance (sharp)
        val sharpFrame = ByteArray(width * height) { idx ->
            val x = idx % width
            val y = idx / width
            if ((x + y) % 2 == 0) 240.toByte() else 15.toByte()
        }
        val sharpEval = KeyframeBlurGate.evaluateFrame(sharpFrame, flatFrame, width, height)
        assertTrue(sharpEval.shouldDispatch)
        assertTrue(sharpEval.sharpnessVariance > 85.0)

        // Duplicate identical sharp frame -> rejected by motion delta gate
        val dupEval = KeyframeBlurGate.evaluateFrame(sharpFrame, sharpFrame, width, height)
        assertFalse(dupEval.shouldDispatch)
    }
}
