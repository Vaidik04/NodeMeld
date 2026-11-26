package org.swarmos.executor

import kotlin.math.abs

/**
 * Deterministic Keyframe & Sharpness Gate for live continuous camera ingestion.
 * Scores 8-bit grayscale luminance arrays via discrete Laplacian variance (focus sharpness)
 * and mean absolute frame-to-frame difference (motion/scene change) before dispatching
 * frames to the distributed swarm queue.
 */
object KeyframeBlurGate {

    data class FrameGateResult(
        val shouldDispatch: Boolean,
        val sharpnessVariance: Double,
        val motionDelta: Double,
        val reason: String
    )

    /**
     * Computes discrete Laplacian variance over a 2D grayscale luminance buffer [luma].
     * Higher variance indicates sharper edges (less motion blur).
     */
    fun computeLaplacianVariance(luma: ByteArray, width: Int, height: Int): Double {
        if (width < 3 || height < 3 || luma.size < width * height) return 0.0

        var sum = 0.0
        var sumSq = 0.0
        var count = 0

        for (y in 1 until height - 1) {
            val rowOffset = y * width
            for (x in 1 until width - 1) {
                val c = luma[rowOffset + x].toInt() and 0xFF
                val up = luma[(y - 1) * width + x].toInt() and 0xFF
                val down = luma[(y + 1) * width + x].toInt() and 0xFF
                val left = luma[rowOffset + (x - 1)].toInt() and 0xFF
                val right = luma[rowOffset + (x + 1)].toInt() and 0xFF

                val laplacian = (up + down + left + right - 4 * c).toDouble()
                sum += laplacian
                sumSq += laplacian * laplacian
                count++
            }
        }

        if (count == 0) return 0.0
        val mean = sum / count
        return (sumSq / count) - (mean * mean)
    }

    /**
     * Computes normalized mean absolute difference [0..255] between two equal-sized frames.
     */
    fun computeMotionDelta(currentLuma: ByteArray, previousLuma: ByteArray?): Double {
        if (previousLuma == null || currentLuma.size != previousLuma.size || currentLuma.isEmpty()) {
            return 255.0
        }
        var diffSum = 0L
        for (i in currentLuma.indices) {
            val a = currentLuma[i].toInt() and 0xFF
            val b = previousLuma[i].toInt() and 0xFF
            diffSum += abs(a - b)
        }
        return diffSum.toDouble() / currentLuma.size
    }

    fun evaluateFrame(
        currentLuma: ByteArray,
        previousLuma: ByteArray?,
        width: Int,
        height: Int,
        minSharpnessVariance: Double = 85.0,
        minMotionDelta: Double = 4.0
    ): FrameGateResult {
        val sharpness = computeLaplacianVariance(currentLuma, width, height)
        val motion = computeMotionDelta(currentLuma, previousLuma)

        return when {
            sharpness < minSharpnessVariance -> FrameGateResult(
                shouldDispatch = false,
                sharpnessVariance = sharpness,
                motionDelta = motion,
                reason = "Rejected blurry frame (variance=${"%.1f".format(sharpness)} < $minSharpnessVariance)"
            )
            motion < minMotionDelta -> FrameGateResult(
                shouldDispatch = false,
                sharpnessVariance = sharpness,
                motionDelta = motion,
                reason = "Skipped redundant static frame (delta=${"%.1f".format(motion)} < $minMotionDelta)"
            )
            else -> FrameGateResult(
                shouldDispatch = true,
                sharpnessVariance = sharpness,
                motionDelta = motion,
                reason = "Keyframe accepted for swarm dispatch"
            )
        }
    }
}
