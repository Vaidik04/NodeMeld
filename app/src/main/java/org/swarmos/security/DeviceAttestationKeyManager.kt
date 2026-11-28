package org.swarmos.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PublicKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/**
 * Manages device-rooted cryptographic key pairs for signing and verifying distributed task payloads.
 * Generates EC P-256 keys inside AndroidKeyStore (with hardware attestation challenge when supported)
 * and falls back cleanly to JVM EC/RSA in unit test environments.
 */
class DeviceAttestationKeyManager(
    private val keyAlias: String = "swarmos_attestation_key",
    private val useHardwareStore: Boolean = true,
    private val attestationChallenge: ByteArray = "NodeMeld-Edge-Attestation-v1".toByteArray(Charsets.UTF_8)
) {
    private var cachedKeyPair: KeyPair? = null
    private var certificateChainEncoded: List<ByteArray> = emptyList()
    private var hardwareBacked: Boolean = false

    init {
        ensureKeyPair()
    }

    private fun ensureKeyPair() {
        if (useHardwareStore) {
            try {
                val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                if (!keyStore.containsAlias(keyAlias)) {
                    val keyGen = KeyPairGenerator.getInstance(
                        KeyProperties.KEY_ALGORITHM_EC,
                        "AndroidKeyStore"
                    )
                    val specBuilder = KeyGenParameterSpec.Builder(
                        keyAlias,
                        KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
                    )
                        .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                        .setDigests(KeyProperties.DIGEST_SHA256)

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        specBuilder.setAttestationChallenge(attestationChallenge)
                    }

                    keyGen.initialize(specBuilder.build())
                    cachedKeyPair = keyGen.generateKeyPair()
                }

                val entry = keyStore.getEntry(keyAlias, null) as? KeyStore.PrivateKeyEntry
                if (entry != null) {
                    cachedKeyPair = KeyPair(entry.certificate.publicKey, entry.privateKey)
                    certificateChainEncoded = entry.certificateChain?.map { it.encoded } ?: emptyList()
                    hardwareBacked = true
                    return
                }
            } catch (_: Exception) {
                // Fallback to software keypair if AndroidKeyStore is not available (e.g. JVM unit tests)
            }
        }

        // Generate standard EC P-256 KeyPair
        try {
            val keyGen = KeyPairGenerator.getInstance("EC")
            keyGen.initialize(ECGenParameterSpec("secp256r1"))
            cachedKeyPair = keyGen.generateKeyPair()
        } catch (_: Exception) {
            val rsaGen = KeyPairGenerator.getInstance("RSA")
            rsaGen.initialize(2048)
            cachedKeyPair = rsaGen.generateKeyPair()
        }
        hardwareBacked = false
    }

    fun isHardwareBacked(): Boolean = hardwareBacked

    fun getCertificateChainHex(): List<String> =
        certificateChainEncoded.map { bytes -> bytes.joinToString("") { "%02x".format(it) } }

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
        } catch (_: Exception) {
            false
        }
    }
}
