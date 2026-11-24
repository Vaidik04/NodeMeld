package org.swarmos.transport

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class NsdTransportFrameTest {

    @Test
    fun testEncodeAndDecodeHandshakeFrame() {
        val payload = "Peer-Device-99".toByteArray(Charsets.UTF_8)
        val frame = NsdFrame(
            type = NsdFrame.TYPE_HANDSHAKE,
            payloadId = 42L,
            data = payload
        )

        val encoded = NsdFrameCodec.encode(frame)
        val decoded = NsdFrameCodec.readFrame(ByteArrayInputStream(encoded))

        assertEquals(NsdFrame.TYPE_HANDSHAKE, decoded.type)
        assertEquals(42L, decoded.payloadId)
        assertArrayEquals(payload, decoded.data)
        assertEquals("Peer-Device-99", decoded.data.toString(Charsets.UTF_8))
    }

    @Test
    fun testEncodeAndDecodeBytesFrame() {
        val testBytes = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, -1, -2)
        val frame = NsdFrame(
            type = NsdFrame.TYPE_BYTES,
            payloadId = 1001L,
            data = testBytes
        )

        val bos = ByteArrayOutputStream()
        NsdFrameCodec.writeFrame(frame, bos)

        val decoded = NsdFrameCodec.readFrame(ByteArrayInputStream(bos.toByteArray()))
        assertEquals(NsdFrame.TYPE_BYTES, decoded.type)
        assertEquals(1001L, decoded.payloadId)
        assertArrayEquals(testBytes, decoded.data)
    }

    @Test
    fun testRejectInvalidMagic() {
        val corruptBytes = byteArrayOf(0x00, 0x00, 0x01, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0)
        assertThrows(IllegalArgumentException::class.java) {
            NsdFrameCodec.readFrame(ByteArrayInputStream(corruptBytes))
        }
    }

    @Test
    fun testEmptyDataPayload() {
        val frame = NsdFrame(
            type = NsdFrame.TYPE_DISCONNECT,
            payloadId = 9999L,
            data = ByteArray(0)
        )

        val encoded = NsdFrameCodec.encode(frame)
        val decoded = NsdFrameCodec.readFrame(ByteArrayInputStream(encoded))

        assertEquals(NsdFrame.TYPE_DISCONNECT, decoded.type)
        assertEquals(9999L, decoded.payloadId)
        assertEquals(0, decoded.data.size)
    }

    @Test
    fun testFileChunkPayloadRoundtrip() {
        val mockFileBytes = ByteArray(4096) { (it % 256).toByte() }
        val frame = NsdFrame(
            type = NsdFrame.TYPE_FILE,
            payloadId = 555L,
            data = mockFileBytes
        )

        val encoded = NsdFrameCodec.encode(frame)
        val decoded = NsdFrameCodec.readFrame(ByteArrayInputStream(encoded))

        assertEquals(NsdFrame.TYPE_FILE, decoded.type)
        assertEquals(555L, decoded.payloadId)
        assertArrayEquals(mockFileBytes, decoded.data)
    }
}
