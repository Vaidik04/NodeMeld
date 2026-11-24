package org.swarmos.security

import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/**
 * Manages device-rooted cryptographic key pairs for signing and verifying distributed task payloads.
 * Uses AndroidKeyStore on physical devices, with a fallback to JVM standard EC for local unit testing.
 */
class DeviceAttestationKeyManager(
    private val keyAlias: String = "swarmos_attestation_key",
    private val useHardwareStore: Boolean = true
) {
    private var cachedKeyPair: KeyPair? = null

    init {
        ensureKeyPair()
    }

    private fun ensureKeyPair() {
        if (useHardwareStore) {
            try {
                val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                if (keyStore.containsAlias(keyAlias)) {
                    val entry = keyStore.getEntry(keyAlias, null) as? KeyStore.PrivateKeyEntry
                    if (entry != null) {
                        cachedKeyPair = KeyPair(entry.certificate.publicKey, entry.privateKey)
                        return
                    }
                }
            } catch (e: Exception) {
                // Fallback to software keypair if AndroidKeyStore is not initialized (e.g. JVM tests)
            }
        }

        // Generate standard EC P-256 KeyPair
        try {
            val keyGen = KeyPairGenerator.getInstance("EC")
            keyGen.initialize(ECGenParameterSpec("secp256r1"))
            cachedKeyPair = keyGen.generateKeyPair()
        } catch (e: Exception) {
            // RSA fallback if EC curve not present
            val rsaGen = KeyPairGenerator.getInstance("RSA")
            rsaGen.initialize(2048)
            cachedKeyPair = rsaGen.generateKeyPair()
        }
    }

    fun getPublicKey(): PublicKey {
        return cachedKeyPair?.public ?: throw IllegalStateException("Key pair not initialized")
    }

    fun getPublicKeyHex(): String {
        return getPublicKey().encoded.joinToString("") { "%02x".format(it) }
    }

    /**
     * Signs data using the device private key with SHA256withECDSA (or SHA256withRSA fallback).
     */
    fun sign(data: ByteArray): ByteArray {
        val privateKey = cachedKeyPair?.private ?: throw IllegalStateException("Private key not available")
        val algorithm = if (privateKey.algorithm == "EC") "SHA256withECDSA" else "SHA256withRSA"
        val signer = Signature.getInstance(algorithm)
        signer.initSign(privateKey)
        signer.update(data)
        return signer.sign()
    }

    fun signHex(data: ByteArray): String {
        return sign(data).joinToString("") { "%02x".format(it) }
    }

    /**
     * Verifies signature of data against a given public key.
     */
    fun verify(publicKey: PublicKey, data: ByteArray, signature: ByteArray): Boolean {
        return try {
            val algorithm = if (publicKey.algorithm == "EC") "SHA256withECDSA" else "SHA256withRSA"
            val verifier = Signature.getInstance(algorithm)
            verifier.initVerify(publicKey)
            verifier.update(data)
            verifier.verify(signature)
        } catch (e: Exception) {
            false
        }
    }
}
