package org.swarmos.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.AEADBadTagException

class SecureSessionCryptoTest {

    @Test
    fun testEcdhSessionAgreementAndSasMatch() {
        val alice = SecureSessionCrypto()
        val bob = SecureSessionCrypto()

        val aliceSas = alice.establishSession(bob.getLocalPublicKeyBytes())
        val bobSas = bob.establishSession(alice.getLocalPublicKeyBytes())

        assertEquals(6, aliceSas.length)
        assertEquals(aliceSas, bobSas)
        assertTrue(alice.isEstablished())
        assertTrue(bob.isEstablished())
    }

    @Test
    fun testAesGcmEncryptDecryptRoundTrip() {
        val alice = SecureSessionCrypto()
        val bob = SecureSessionCrypto()
        alice.establishSession(bob.getLocalPublicKeyBytes())
        bob.establishSession(alice.getLocalPublicKeyBytes())

        val message = "Sensitive offline document OCR payload".toByteArray(Charsets.UTF_8)
        val aad = "task-42".toByteArray(Charsets.UTF_8)

        val encrypted = alice.encrypt(message, aad)
        assertNotEquals(String(message), String(encrypted))

        val decrypted = bob.decrypt(encrypted, aad)
        assertArrayEquals(message, decrypted)
    }

    @Test
    fun testTamperedCiphertextRejected() {
        val alice = SecureSessionCrypto()
        val bob = SecureSessionCrypto()
        alice.establishSession(bob.getLocalPublicKeyBytes())
        bob.establishSession(alice.getLocalPublicKeyBytes())

        val encrypted = alice.encrypt("Authentic payload".toByteArray())
        encrypted[encrypted.size - 1] = (encrypted.last().toInt() xor 0xFF).toByte()

        assertThrows(AEADBadTagException::class.java) {
            bob.decrypt(encrypted)
        }
    }

    @Test
    fun testDeviceAttestationSignAndVerify() {
        val keyManager = DeviceAttestationKeyManager(useHardwareStore = false)
        val data = "SwarmOS-Result-SHA256-abc123".toByteArray()
        val sig = keyManager.sign(data)

        assertTrue(keyManager.verify(keyManager.getPublicKey(), data, sig))
    }
}
