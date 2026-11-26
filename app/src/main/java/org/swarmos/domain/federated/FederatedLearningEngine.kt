package org.swarmos.domain.federated

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.swarmos.data.local.FederatedRoundEntity
import org.swarmos.domain.model.FederatedRound
import java.util.Random

data class ClientModelUpdate(
    val peerId: String,
    val sampleCount: Int,
    val weights: List<Double>,
    val localLoss: Double
)

/**
 * Educational Federated Learning Engine using transparent Federated Averaging (FedAvg).
 * Discloses clearly that vanilla FedAvg does not guarantee differential privacy.
 */
class FederatedLearningEngine(
    private val featureDimension: Int = 4
) {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Aggregates client weight updates using FedAvg:
     * w_global = sum( (n_k / N_total) * w_k )
     */
    fun aggregate(updates: List<ClientModelUpdate>, roundNumber: Int, modelVersion: Int): FederatedRound {
        require(updates.isNotEmpty()) { "Cannot aggregate empty updates" }

        val totalSamples = updates.sumOf { it.sampleCount }
        require(totalSamples > 0) { "Total samples must be positive" }

        val aggregatedWeights = DoubleArray(featureDimension) { 0.0 }
        var weightedLossSum = 0.0

        for (update in updates) {
            require(update.weights.size == featureDimension) {
                "Weight dimension mismatch: expected $featureDimension, got ${update.weights.size}"
            }
            val weightFraction = update.sampleCount.toDouble() / totalSamples.toDouble()
            weightedLossSum += update.localLoss * weightFraction

            for (i in 0 until featureDimension) {
                aggregatedWeights[i] += update.weights[i] * weightFraction
            }
        }

        return FederatedRound(
            roundNumber = roundNumber,
            modelVersion = modelVersion + 1,
            participatingPeers = updates.size,
            aggregatedWeights = aggregatedWeights.toList(),
            meanLoss = String.format(java.util.Locale.US, "%.4f", weightedLossSum).toDouble(),
            timestamp = System.currentTimeMillis()
        )
    }

    /**
     * Generates a synthetic client update simulating local on-device gradient steps.
     */
    fun generateSyntheticClientUpdate(peerId: String, currentWeights: List<Double>, seed: Long): ClientModelUpdate {
        val rand = Random(seed)
        val sampleCount = 50 + rand.nextInt(150) // 50 to 200 samples

        // Simulate local gradient descent with slight local variation
        val updatedWeights = currentWeights.map { w ->
            val gradientStep = (rand.nextDouble() - 0.5) * 0.1
            val noise = (rand.nextDouble() - 0.5) * 0.02
            w + gradientStep + noise
        }
        val loss = (0.2 + rand.nextDouble() * 0.3).coerceAtLeast(0.01)

        return ClientModelUpdate(
            peerId = peerId,
            sampleCount = sampleCount,
            weights = updatedWeights,
            localLoss = loss
        )
    }

    /**
     * Differential Privacy (DP-SGD): clips L2 norm of client weight delta to [clipNorm]
     * and adds calibrated zero-mean Gaussian noise proportional to [noiseMultiplier] * [clipNorm].
     */
    fun applyDifferentialPrivacy(
        weights: List<Double>,
        clipNorm: Double = 1.0,
        noiseMultiplier: Double = 0.05,
        seed: Long = System.nanoTime()
    ): List<Double> {
        require(weights.size == featureDimension) { "Dimension mismatch" }
        require(clipNorm > 0.0) { "Clip norm must be positive" }
        val l2 = kotlin.math.sqrt(weights.sumOf { it * it })
        val scale = if (l2 > clipNorm) clipNorm / l2 else 1.0
        val rand = Random(seed)
        val sigma = noiseMultiplier * clipNorm
        return weights.map { w ->
            val clipped = w * scale
            val noise = if (sigma > 0.0) rand.nextGaussian() * sigma else 0.0
            clipped + noise
        }
    }

    /**
     * Pairwise Additive Secure Aggregation (SecAgg) masking:
     * generates zero-sum pairwise masks across [peerIds] so individual client updates
     * stay hidden while their aggregate sum cancels all masks identically.
     */
    fun generateZeroSumSecAggMasks(peerIds: List<String>, seed: Long = 42L): Map<String, List<Double>> {
        val masks = peerIds.associateWith { DoubleArray(featureDimension) { 0.0 } }
        for (i in 0 until peerIds.size) {
            for (j in (i + 1) until peerIds.size) {
                val pairRand = Random(seed xor peerIds[i].hashCode().toLong() xor (peerIds[j].hashCode().toLong() shl 16))
                for (d in 0 until featureDimension) {
                    val r = (pairRand.nextDouble() - 0.5) * 10.0
                    masks[peerIds[i]]!![d] += r
                    masks[peerIds[j]]!![d] -= r
                }
            }
        }
        return masks.mapValues { it.value.toList() }
    }

    fun toEntity(round: FederatedRound): FederatedRoundEntity {
        return FederatedRoundEntity(
            roundNumber = round.roundNumber,
            modelVersion = round.modelVersion,
            participatingPeers = round.participatingPeers,
            weightsJson = json.encodeToString(round.aggregatedWeights),
            meanLoss = round.meanLoss,
            timestamp = round.timestamp
        )
    }
}

