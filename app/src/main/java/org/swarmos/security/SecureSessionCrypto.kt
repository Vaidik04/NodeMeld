package org.swarmos.security

import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Ephemeral ECDH P-256 + HKDF-SHA256 + AES-256-GCM authenticated encryption engine
 * for securing peer-to-peer socket transports (e.g. NsdSocketTransport) with forward secrecy
 * and verifiable 6-digit Short Authentication String (SAS) pairing digits.
 */
class SecureSessionCrypto {

    companion object {
        private const val GCM_TAG_BITS = 128
        private const val NONCE_BYTES = 12
        private const val AES_KEY_BYTES = 32
        private val HKDF_INFO = "NodeMeld-E2EE-Session-v1".toByteArray(Charsets.UTF_8)
    }

    private val localKeyPair: KeyPair = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()

    private val secureRandom = SecureRandom()
    private var sessionKey: SecretKey? = null
    private var sasVerificationDigits: String? = null

    /**
     * Returns the X.509-encoded ephemeral EC P-256 public key to send to the peer.
     */
    fun getLocalPublicKeyBytes(): ByteArray = localKeyPair.public.encoded

    /**
     * Completes ECDH key agreement with the peer's X.509 public key and derives
     * a 256-bit AES-GCM session key and 6-digit SAS verification code via HKDF-SHA256.
     */
    fun establishSession(peerPublicKeyBytes: ByteArray): String {
        val keyFactory = KeyFactory.getInstance("EC")
        val peerPublicKey = keyFactory.generatePublic(X509EncodedKeySpec(peerPublicKeyBytes))

        val keyAgreement = KeyAgreement.getInstance("ECDH")
        keyAgreement.init(localKeyPair.private)
        keyAgreement.doPhase(peerPublicKey, true)
        val sharedSecret = keyAgreement.generateSecret()

        // Canonical salt from sorted public keys so both sides derive identical salt & SAS
        val localPub = getLocalPublicKeyBytes()
        val first = if (compareBytes(localPub, peerPublicKeyBytes) <= 0) localPub else peerPublicKeyBytes
        val second = if (compareBytes(localPub, peerPublicKeyBytes) <= 0) peerPublicKeyBytes else localPub

        val saltDigest = MessageDigest.getInstance("SHA-256").apply {
            update(first)
            update(second)
        }.digest()

        val okm = hkdfSha256(ikm = sharedSecret, salt = saltDigest, info = HKDF_INFO, length = AES_KEY_BYTES + 4)
        val aesKeyBytes = okm.copyOfRange(0, AES_KEY_BYTES)
        val sasInt = ByteBuffer.wrap(okm, AES_KEY_BYTES, 4).int
        val digits = String.format("%06d", kotlin.math.abs(sasInt % 1_000_000))

        sessionKey = SecretKeySpec(aesKeyBytes, "AES")
        sasVerificationDigits = digits
        return digits
    }

    fun isEstablished(): Boolean = sessionKey != null

    fun getSasDigits(): String? = sasVerificationDigits

    /**
     * Encrypts plaintext using AES-256-GCM with a fresh random 96-bit nonce.
     * Output format: [12-byte nonce][ciphertext + 16-byte GCM tag].
     */
    fun encrypt(plaintext: ByteArray, associatedData: ByteArray = ByteArray(0)): ByteArray {
        val key = sessionKey ?: throw IllegalStateException("Session key not established")
        val nonce = ByteArray(NONCE_BYTES).also { secureRandom.nextBytes(it) }

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, nonce))
        if (associatedData.isNotEmpty()) {
            cipher.updateAAD(associatedData)
        }
        val ciphertext = cipher.doFinal(plaintext)

        return ByteArray(NONCE_BYTES + ciphertext.size).apply {
            System.arraycopy(nonce, 0, this, 0, NONCE_BYTES)
            System.arraycopy(ciphertext, 0, this, NONCE_BYTES, ciphertext.size)
        }
    }

    /**
     * Decrypts AES-256-GCM ciphertext produced by [encrypt].
     */
    fun decrypt(encryptedPayload: ByteArray, associatedData: ByteArray = ByteArray(0)): ByteArray {
        val key = sessionKey ?: throw IllegalStateException("Session key not established")
        require(encryptedPayload.size > NONCE_BYTES + 16) {
            "Encrypted payload too short (${encryptedPayload.size} bytes)"
        }

        val nonce = encryptedPayload.copyOfRange(0, NONCE_BYTES)
        val ciphertext = encryptedPayload.copyOfRange(NONCE_BYTES, encryptedPayload.size)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, nonce))
        if (associatedData.isNotEmpty()) {
            cipher.updateAAD(associatedData)
        }
        return cipher.doFinal(ciphertext)
    }

    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val prkMac = Mac.getInstance("HmacSHA256")
        prkMac.init(SecretKeySpec(salt, "HmacSHA256"))
        val prk = prkMac.doFinal(ikm)

        val okm = ByteArray(length)
        var t = ByteArray(0)
        var offset = 0
        var counter = 1
        while (offset < length) {
            val expandMac = Mac.getInstance("HmacSHA256")
            expandMac.init(SecretKeySpec(prk, "HmacSHA256"))
            expandMac.update(t)
            expandMac.update(info)
            expandMac.update(counter.toByte())
            t = expandMac.doFinal()
            val copyLen = minOf(t.size, length - offset)
            System.arraycopy(t, 0, okm, offset, copyLen)
            offset += copyLen
            counter++
        }
        return okm
    }

    private fun compareBytes(a: ByteArray, b: ByteArray): Int {
        val minLen = minOf(a.size, b.size)
        for (i in 0 until minLen) {
            val cmp = (a[i].toInt() and 0xFF) - (b[i].toInt() and 0xFF)
            if (cmp != 0) return cmp
        }
        return a.size - b.size
    }
}
