package org.swarmos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.swarmos.domain.federated.ClientModelUpdate
import org.swarmos.domain.federated.FederatedLearningEngine

class FederatedLearningTest {

    private val engine = FederatedLearningEngine(featureDimension = 4)

    @Test
    fun `FedAvg computes exact weighted average for equal client samples`() {
        val updates = listOf(
            ClientModelUpdate(
                peerId = "peer-1",
                sampleCount = 100,
                weights = listOf(1.0, 2.0, 3.0, 4.0),
                localLoss = 0.5
            ),
            ClientModelUpdate(
                peerId = "peer-2",
                sampleCount = 100,
                weights = listOf(3.0, 4.0, 5.0, 6.0),
                localLoss = 0.3
            )
        )

        val round = engine.aggregate(updates, roundNumber = 1, modelVersion = 0)

        assertEquals(1, round.roundNumber)
        assertEquals(1, round.modelVersion)
        assertEquals(2, round.participatingPeers)

        // Equal weights -> midpoint: [2.0, 3.0, 4.0, 5.0]
        assertEquals(2.0, round.aggregatedWeights[0], 0.0001)
        assertEquals(3.0, round.aggregatedWeights[1], 0.0001)
        assertEquals(4.0, round.aggregatedWeights[2], 0.0001)
        assertEquals(5.0, round.aggregatedWeights[3], 0.0001)
        assertEquals(0.4, round.meanLoss, 0.0001)
    }

    @Test
    fun `FedAvg weights proportionality by sample count`() {
        // Client 1 has 75% of samples (300), Client 2 has 25% of samples (100)
        val updates = listOf(
            ClientModelUpdate(
                peerId = "peer-1",
                sampleCount = 300,
                weights = listOf(1.0, 0.0, 0.0, 0.0),
                localLoss = 0.2
            ),
            ClientModelUpdate(
                peerId = "peer-2",
                sampleCount = 100,
                weights = listOf(5.0, 0.0, 0.0, 0.0),
                localLoss = 0.6
            )
        )

        val round = engine.aggregate(updates, roundNumber = 2, modelVersion = 1)

        // Expected weight: 0.75 * 1.0 + 0.25 * 5.0 = 0.75 + 1.25 = 2.0
        assertEquals(2.0, round.aggregatedWeights[0], 0.0001)
        // Expected loss: 0.75 * 0.2 + 0.25 * 0.6 = 0.15 + 0.15 = 0.30
        assertEquals(0.3, round.meanLoss, 0.0001)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `FedAvg rejects empty updates list`() {
        engine.aggregate(emptyList(), roundNumber = 1, modelVersion = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `FedAvg rejects dimension mismatch`() {
        val badUpdate = ClientModelUpdate(
            peerId = "peer-bad",
            sampleCount = 50,
            weights = listOf(1.0, 2.0), // dimension 2 != 4
            localLoss = 0.1
        )
        engine.aggregate(listOf(badUpdate), roundNumber = 1, modelVersion = 0)
    }

    @Test
    fun `synthetic client update generates non-zero weights and valid loss`() {
        val initialWeights = listOf(0.5, 0.5, 0.5, 0.5)
        val update = engine.generateSyntheticClientUpdate("peer-sim", initialWeights, seed = 999L)

        assertEquals("peer-sim", update.peerId)
        assertTrue(update.sampleCount >= 50)
        assertEquals(4, update.weights.size)
        assertTrue(update.localLoss > 0.0)
    }

    @Test
    fun `DP-SGD clips L2 norm and SecAgg pairwise masks sum to zero`() {
        val largeWeights = listOf(10.0, 0.0, 0.0, 0.0)
        val clipped = engine.applyDifferentialPrivacy(largeWeights, clipNorm = 2.0, noiseMultiplier = 0.0)
        assertEquals(2.0, clipped[0], 0.0001)

        val masks = engine.generateZeroSumSecAggMasks(listOf("p1", "p2", "p3"), seed = 123L)
        for (d in 0 until 4) {
            val sumDim = masks.values.sumOf { it[d] }
            assertEquals(0.0, sumDim, 1e-9)
        }
    }
}

