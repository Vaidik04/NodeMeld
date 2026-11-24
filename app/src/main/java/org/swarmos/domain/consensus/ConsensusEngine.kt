package org.swarmos.domain.consensus

/**
 * Task result submitted by a peer for consensus evaluation.
 */
data class TaskResultSubmission(
    val taskId: String,
    val peerId: String,
    val outputSha256: String,
    val outputText: String,
    val durationMs: Long,
    val signatureHex: String? = null
)

/**
 * The evaluation outcome of consensus verification.
 */
sealed interface ConsensusOutcome {
    /**
     * Multiple independent nodes executed the task and produced identical output hashes.
     */
    data class VerifiedMatch(
        val taskId: String,
        val matchingSha256: String,
        val winningText: String,
        val agreeingPeers: List<String>,
        val verificationLevel: String = "CONSENSUS_VERIFIED"
    ) : ConsensusOutcome

    /**
     * Two independent nodes produced divergent output hashes for the exact same input.
     * Indicates failure injection, model discrepancy, or worker malfunction.
     */
    data class Disputed(
        val taskId: String,
        val primaryPeer: String,
        val primarySha256: String,
        val replicaPeer: String,
        val replicaSha256: String,
        val disputeReason: String = "Cryptographic output SHA-256 mismatch between worker nodes"
    ) : ConsensusOutcome

    /**
     * Single submission registered; awaiting secondary consensus replica.
     */
    data class AwaitingReplica(
        val taskId: String,
        val primaryPeer: String,
        val primarySha256: String
    ) : ConsensusOutcome
}

/**
 * Verifies deterministic computational consensus across independent swarm peers.
 * Enforces tamper-evidence and prevents duplicate/faulty results from poisoning the Room database.
 */
class ConsensusVerificationEngine(
    private val consensusRequired: Boolean = true
) {
    // taskId -> list of submissions
    private val submissions = mutableMapOf<String, MutableList<TaskResultSubmission>>()

    /**
     * Registers a new result submission and evaluates consensus.
     */
    @Synchronized
    fun submitResult(submission: TaskResultSubmission): ConsensusOutcome {
        val list = submissions.getOrPut(submission.taskId) { mutableListOf() }
        list.add(submission)

        if (!consensusRequired) {
            return ConsensusOutcome.VerifiedMatch(
                taskId = submission.taskId,
                matchingSha256 = submission.outputSha256,
                winningText = submission.outputText,
                agreeingPeers = listOf(submission.peerId),
                verificationLevel = "TRANSFER_VALIDATED"
            )
        }

        if (list.size == 1) {
            return ConsensusOutcome.AwaitingReplica(
                taskId = submission.taskId,
                primaryPeer = submission.peerId,
                primarySha256 = submission.outputSha256
            )
        }

        val primary = list[0]
        val replica = list[1]

        return if (primary.outputSha256 == replica.outputSha256) {
            ConsensusOutcome.VerifiedMatch(
                taskId = submission.taskId,
                matchingSha256 = primary.outputSha256,
                winningText = primary.outputText,
                agreeingPeers = listOf(primary.peerId, replica.peerId)
            )
        } else {
            ConsensusOutcome.Disputed(
                taskId = submission.taskId,
                primaryPeer = primary.peerId,
                primarySha256 = primary.outputSha256,
                replicaPeer = replica.peerId,
                replicaSha256 = replica.outputSha256
            )
        }
    }

    @Synchronized
    fun getSubmissions(taskId: String): List<TaskResultSubmission> {
        return submissions[taskId]?.toList() ?: emptyList()
    }

    @Synchronized
    fun clear() {
        submissions.clear()
    }
}
