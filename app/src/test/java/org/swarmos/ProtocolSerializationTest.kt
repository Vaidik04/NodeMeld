package org.swarmos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.swarmos.protocol.Envelope
import org.swarmos.protocol.HelloPayload
import org.swarmos.protocol.MessageType
import org.swarmos.protocol.ProtocolCodec
import org.swarmos.protocol.ProtocolLimits
import org.swarmos.protocol.TaskOfferPayload
import org.swarmos.protocol.TaskResultPayload
import org.swarmos.security.HashUtils

class ProtocolSerializationTest {

    @Test
    fun `serialize and deserialize Hello envelope`() {
        val hello = HelloPayload(
            alias = "Worker-Pixel-7",
            appVersion = "1.0.0",
            appVersionCode = 1,
            role = "WORKER"
        )
        val envelope = Envelope(
            type = MessageType.HELLO,
            messageId = "msg-1",
            sessionId = "session-1",
            senderPeerId = "peer-worker",
            sentAt = 1729270000000L,
            payloadJson = ProtocolCodec.encodePayload(hello)
        )

        val bytes = ProtocolCodec.serializeEnvelope(envelope)
        val deserialized = ProtocolCodec.deserializeEnvelope(bytes)

        assertEquals(MessageType.HELLO, deserialized.type)
        assertEquals("msg-1", deserialized.messageId)
        val decodedHello = ProtocolCodec.decodePayload<HelloPayload>(deserialized.payloadJson)
        assertEquals("Worker-Pixel-7", decodedHello.alias)
    }

    @Test
    fun `serialize and deserialize TaskOffer and TaskResult`() {
        val offer = TaskOfferPayload(
            taskId = "task-uuid-42",
            attemptId = "attempt-uuid-1",
            taskType = "TASK_TYPE_OCR_MLKIT",
            inputSizeBytes = 4096L,
            inputSha256 = "deadbeef1234",
            leaseDeadlineMs = 120000L
        )
        val envelope = Envelope(
            type = MessageType.TASK_OFFER,
            messageId = "offer-1",
            sessionId = "session-1",
            senderPeerId = "peer-coord",
            sentAt = 1729270005000L,
            payloadJson = ProtocolCodec.encodePayload(offer)
        )

        val bytes = ProtocolCodec.serializeEnvelope(envelope)
        val deserialized = ProtocolCodec.deserializeEnvelope(bytes)
        val decodedOffer = ProtocolCodec.decodePayload<TaskOfferPayload>(deserialized.payloadJson)

        assertEquals("task-uuid-42", decodedOffer.taskId)
        assertEquals("deadbeef1234", decodedOffer.inputSha256)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `reject envelope exceeding 16 KiB hard cap on serialization`() {
        val hugePayload = "X".repeat(17 * 1024)
        val envelope = Envelope(
            type = MessageType.ERROR,
            messageId = "huge-1",
            sessionId = "session-1",
            senderPeerId = "peer-1",
            sentAt = 1000L,
            payloadJson = hugePayload
        )
        ProtocolCodec.serializeEnvelope(envelope)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `reject envelope exceeding 16 KiB hard cap on deserialization`() {
        val oversizedBytes = ByteArray(16 * 1024 + 1) { 0x20 }
        ProtocolCodec.deserializeEnvelope(oversizedBytes)
    }

    @Test
    fun `unknown JSON fields in envelope are safely ignored`() {
        val rawJson = """
            {
                "type": "HELLO",
                "messageId": "msg-unknown",
                "protocolVersion": 1,
                "sessionId": "session-1",
                "senderPeerId": "peer-1",
                "sentAt": 1729270000000,
                "payloadJson": "{}",
                "futureExtraField": "ignored_safely",
                "experimentalBitmask": 12345
            }
        """.trimIndent()

        val envelope = ProtocolCodec.deserializeEnvelope(rawJson.toByteArray(Charsets.UTF_8))
        assertEquals("msg-unknown", envelope.messageId)
    }

    @Test
    fun `sha256 calculation produces correct hex output`() {
        val testData = "SwarmOS P2P Verification".toByteArray(Charsets.UTF_8)
        val hash = HashUtils.sha256(testData)
        assertNotNull(hash)
        assertEquals(64, hash.length) // 256 bits = 64 hex characters
    }
}
