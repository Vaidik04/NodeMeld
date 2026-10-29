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

