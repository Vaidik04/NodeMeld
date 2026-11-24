package org.swarmos.domain.consensus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.swarmos.security.DeviceAttestationKeyManager
import org.swarmos.security.HashUtils

class ConsensusVerificationTest {

    @Test
    fun `matching submissions produce VerifiedMatch consensus`() {
        val engine = ConsensusVerificationEngine(consensusRequired = true)
        val text = "Invoice Total: \$140.00"
        val hash = HashUtils.sha256(text.toByteArray())

        val sub1 = TaskResultSubmission(
            taskId = "task-100",
            peerId = "peer-alpha",
            outputSha256 = hash,
            outputText = text,
            durationMs = 320L
        )

        val outcome1 = engine.submitResult(sub1)
        assertTrue(outcome1 is ConsensusOutcome.AwaitingReplica)

        val sub2 = TaskResultSubmission(
            taskId = "task-100",
            peerId = "peer-beta",
            outputSha256 = hash,
            outputText = text,
            durationMs = 290L
        )

        val outcome2 = engine.submitResult(sub2)
        assertTrue(outcome2 is ConsensusOutcome.VerifiedMatch)
        val verified = outcome2 as ConsensusOutcome.VerifiedMatch
        assertEquals("task-100", verified.taskId)
        assertEquals(hash, verified.matchingSha256)
        assertEquals(text, verified.winningText)
        assertEquals(listOf("peer-alpha", "peer-beta"), verified.agreeingPeers)
        assertEquals("CONSENSUS_VERIFIED", verified.verificationLevel)
    }

    @Test
    fun `divergent submissions produce Disputed consensus outcome`() {
        val engine = ConsensusVerificationEngine(consensusRequired = true)
        val text1 = "Invoice Total: \$140.00"
        val hash1 = HashUtils.sha256(text1.toByteArray())

        val text2 = "Invoice Total: \$999.00 (Tampered or Corrupt)"
        val hash2 = HashUtils.sha256(text2.toByteArray())

        val sub1 = TaskResultSubmission(
            taskId = "task-200",
            peerId = "peer-alpha",
            outputSha256 = hash1,
            outputText = text1,
            durationMs = 300L
        )
        engine.submitResult(sub1)

        val sub2 = TaskResultSubmission(
            taskId = "task-200",
            peerId = "peer-malicious",
            outputSha256 = hash2,
            outputText = text2,
            durationMs = 150L
        )
        val outcome = engine.submitResult(sub2)

        assertTrue(outcome is ConsensusOutcome.Disputed)
        val disputed = outcome as ConsensusOutcome.Disputed
        assertEquals("task-200", disputed.taskId)
        assertEquals("peer-alpha", disputed.primaryPeer)
        assertEquals(hash1, disputed.primarySha256)
        assertEquals("peer-malicious", disputed.replicaPeer)
        assertEquals(hash2, disputed.replicaSha256)
    }

    @Test
    fun `single node mode accepts single submission directly`() {
        val engine = ConsensusVerificationEngine(consensusRequired = false)
        val text = "Direct validation"
        val hash = HashUtils.sha256(text.toByteArray())

        val sub = TaskResultSubmission(
            taskId = "task-300",
            peerId = "peer-alpha",
            outputSha256 = hash,
            outputText = text,
            durationMs = 200L
        )

        val outcome = engine.submitResult(sub)
        assertTrue(outcome is ConsensusOutcome.VerifiedMatch)
        assertEquals("TRANSFER_VALIDATED", (outcome as ConsensusOutcome.VerifiedMatch).verificationLevel)
    }

    @Test
    fun `device attestation key manager signs and verifies data correctly`() {
        val keyManager = DeviceAttestationKeyManager(useHardwareStore = false)
        val data = "Task payload verification token #99234".toByteArray()

        val signature = keyManager.sign(data)
        assertTrue(signature.isNotEmpty())

        val isValid = keyManager.verify(keyManager.getPublicKey(), data, signature)
        assertTrue(isValid)

        // Altering data should fail verification
        val corruptData = "Task payload verification token #TAMPERED".toByteArray()
        val isCorruptValid = keyManager.verify(keyManager.getPublicKey(), corruptData, signature)
        assertFalse(isCorruptValid)
    }
}
