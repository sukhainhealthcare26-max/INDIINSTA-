package com.example.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Arrays
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedPayload(
    val ciphertext: String,
    val iv: String,
    val senderPublicKey: String,
    val recipientPublicKey: String,
    val version: String = EndToEndEncryptionManager.PROTOCOL_VERSION
)

/**
 * Provides End-to-End Encryption (E2EE) using:
 * - ECDH P-256 (secp256r1) identity key agreement
 * - HKDF-SHA256 conversation-scoped 256-bit key derivation
 * - AES-256-GCM authenticated encryption with per-message 96-bit SecureRandom IV & AAD binding
 * - Hardware-backed AndroidKeyStore master wrapping key (with safe JVM/test fallback)
 */
class EndToEndEncryptionManager(
    private val context: Context? = null
) {
    companion object {
        const val PROTOCOL_VERSION = "e2ee-v1"
        const val OPAQUE_CIPHER_LABEL = "🔒 Encrypted message"

        private const val PREFS_NAME = "instaindi_e2ee_keystore_prefs"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val MASTER_WRAP_ALIAS = "instaindi_e2ee_master_wrap_v1"
        private const val GCM_TAG_BITS = 128
        private const val GCM_IV_BYTES = 12
        private const val AES_KEY_BYTES = 32
        private const val EC_CURVE = "secp256r1"

        private val BASE64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        private val BASE64_DECODE_TABLE = IntArray(128) { -1 }.apply {
            for (i in BASE64_CHARS.indices) {
                this[BASE64_CHARS[i].code] = i
            }
        }

        fun encodeBase64(input: ByteArray): String {
            if (input.isEmpty()) return ""
            val sb = StringBuilder(((input.size + 2) / 3) * 4)
            var i = 0
            while (i < input.size) {
                val b0 = input[i].toInt() and 0xFF
                val b1 = if (i + 1 < input.size) input[i + 1].toInt() and 0xFF else -1
                val b2 = if (i + 2 < input.size) input[i + 2].toInt() and 0xFF else -1
                sb.append(BASE64_CHARS[b0 ushr 2])
                if (b1 != -1) {
                    sb.append(BASE64_CHARS[((b0 and 0x03) shl 4) or (b1 ushr 4)])
                    if (b2 != -1) {
                        sb.append(BASE64_CHARS[((b1 and 0x0F) shl 2) or (b2 ushr 6)])
                        sb.append(BASE64_CHARS[b2 and 0x3F])
                    } else {
                        sb.append(BASE64_CHARS[(b1 and 0x0F) shl 2])
                        sb.append('=')
                    }
                } else {
                    sb.append(BASE64_CHARS[(b0 and 0x03) shl 4])
                    sb.append("==")
                }
                i += 3
            }
            return sb.toString()
        }

        fun decodeBase64(encoded: String): ByteArray {
            val clean = encoded.trim()
            if (clean.isEmpty()) return ByteArray(0)
            if (clean.length % 4 != 0) throw IllegalArgumentException("Malformed Base64 string")
            var padding = 0
            if (clean.endsWith("==")) padding = 2 else if (clean.endsWith("=")) padding = 1
            val out = ByteArray((clean.length * 3) / 4 - padding)
            var outIdx = 0
            var i = 0
            while (i < clean.length) {
                val c0 = decodeChar(clean[i])
                val c1 = decodeChar(clean[i + 1])
                val c2 = if (clean[i + 2] == '=') 0 else decodeChar(clean[i + 2])
                val c3 = if (clean[i + 3] == '=') 0 else decodeChar(clean[i + 3])
                val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
                out[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
                if (clean[i + 2] != '=' && outIdx < out.size) {
                    out[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
                }
                if (clean[i + 3] != '=' && outIdx < out.size) {
                    out[outIdx++] = (triple and 0xFF).toByte()
                }
                i += 4
            }
            return out
        }

        private fun decodeChar(ch: Char): Int {
            val code = ch.code
            if (code >= 128) throw IllegalArgumentException("Invalid Base64 character")
            val v = BASE64_DECODE_TABLE[code]
            if (v < 0) throw IllegalArgumentException("Invalid Base64 character")
            return v
        }
    }

    private val secureRandom = SecureRandom()
    private val memoryKeyPairs = ConcurrentHashMap<String, KeyPair>()

    fun getOrCreateIdentityKeyPair(ownerId: String): KeyPair {
        val normalizedOwner = ownerId.trim().ifBlank { "local_device" }
        memoryKeyPairs[normalizedOwner]?.let { return it }

        synchronized(this) {
            memoryKeyPairs[normalizedOwner]?.let { return it }
            loadPersistedKeyPair(normalizedOwner)?.let { restored ->
                memoryKeyPairs[normalizedOwner] = restored
                return restored
            }
            val generated = generateEcP256KeyPair()
            persistKeyPair(normalizedOwner, generated)
            memoryKeyPairs[normalizedOwner] = generated
            return generated
        }
    }

    fun getPublicKeyBase64(ownerId: String): String {
        val pair = getOrCreateIdentityKeyPair(ownerId)
        return encodeBase64(pair.public.encoded)
    }

    fun rotateIdentityKeyPair(ownerId: String): String {
        val normalizedOwner = ownerId.trim().ifBlank { "local_device" }
        return synchronized(this) {
            val rotated = generateEcP256KeyPair()
            persistKeyPair(normalizedOwner, rotated)
            memoryKeyPairs[normalizedOwner] = rotated
            encodeBase64(rotated.public.encoded)
        }
    }

    fun isValidPublicKeyBase64(publicKeyBase64: String): Boolean {
        return runCatching { decodePublicKey(publicKeyBase64) }.isSuccess
    }

    fun decodePublicKey(publicKeyBase64: String): PublicKey {
        val bytes = decodeBase64(publicKeyBase64)
        val spec = X509EncodedKeySpec(bytes)
        return KeyFactory.getInstance("EC").generatePublic(spec)
    }

    fun computeKeyFingerprint(publicKeyBase64: String): String {
        if (publicKeyBase64.isBlank()) return "Unavailable"
        val bytes = runCatching { decodeBase64(publicKeyBase64) }
            .getOrElse { publicKeyBase64.toByteArray(StandardCharsets.UTF_8) }
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.take(8).joinToString(":") { b -> "%02X".format(b) }
    }

    /**
     * Generates a deterministic 30-digit Safety Number from both participants' public keys.
     * Both parties compute the exact same number regardless of argument order.
     */
    fun computeSafetyNumber(publicKeyABase64: String, publicKeyBBase64: String): String {
        if (publicKeyABase64.isBlank() || publicKeyBBase64.isBlank()) return ""
        val ordered = listOf(publicKeyABase64.trim(), publicKeyBBase64.trim()).sorted()
        val digest = MessageDigest.getInstance("SHA-256").apply {
            update("instaindi-safety-v1".toByteArray(StandardCharsets.UTF_8))
            update(ordered[0].toByteArray(StandardCharsets.UTF_8))
            update("|".toByteArray(StandardCharsets.UTF_8))
            update(ordered[1].toByteArray(StandardCharsets.UTF_8))
        }.digest()

        val digits = StringBuilder(30)
        for (i in 0 until 6) {
            val offset = i * 5
            val value = ((digest[offset].toInt() and 0xFF) shl 24) or
                ((digest[offset + 1].toInt() and 0xFF) shl 16) or
                ((digest[offset + 2].toInt() and 0xFF) shl 8) or
                (digest[offset + 3].toInt() and 0xFF)
            val chunk = ((value.toLong() and 0xFFFFFFFFL) % 100000L).toInt()
            if (i > 0) digits.append(' ')
            digits.append(chunk.toString().padStart(5, '0'))
        }
        return digits.toString()
    }

    fun encryptMessage(
        plaintext: String,
        myOwnerId: String,
        peerPublicKeyBase64: String,
        conversationId: String,
        senderId: String
    ): EncryptedPayload {
        require(plaintext.isNotEmpty()) { "Cannot encrypt empty plaintext" }
        val myPair = getOrCreateIdentityKeyPair(myOwnerId)
        val myPublicBase64 = encodeBase64(myPair.public.encoded)
        val effectivePeerBase64 = peerPublicKeyBase64.trim().ifBlank { myPublicBase64 }
        val peerPublicKey = decodePublicKey(effectivePeerBase64)

        val sharedSecret = deriveEcdhSecret(myPair.private, peerPublicKey)
        val aesKey = hkdfSha256(
            ikm = sharedSecret,
            salt = "$PROTOCOL_VERSION:$conversationId".toByteArray(StandardCharsets.UTF_8),
            info = "aes-256-gcm-chat".toByteArray(StandardCharsets.UTF_8),
            outputLength = AES_KEY_BYTES
        )
        val iv = ByteArray(GCM_IV_BYTES)
        secureRandom.nextBytes(iv)

        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val keySpec = SecretKeySpec(aesKey, "AES")
            val gcmSpec = GCMParameterSpec(GCM_TAG_BITS, iv)
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec)
            val aad = "$conversationId|$senderId".toByteArray(StandardCharsets.UTF_8)
            cipher.updateAAD(aad)
            val encryptedBytes = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            EncryptedPayload(
                ciphertext = encodeBase64(encryptedBytes),
                iv = encodeBase64(iv),
                senderPublicKey = myPublicBase64,
                recipientPublicKey = effectivePeerBase64,
                version = PROTOCOL_VERSION
            )
        } finally {
            Arrays.fill(sharedSecret, 0.toByte())
            Arrays.fill(aesKey, 0.toByte())
        }
    }

    fun decryptMessage(
        ciphertextBase64: String,
        ivBase64: String,
        myOwnerId: String,
        peerPublicKeyBase64: String,
        conversationId: String,
        senderId: String
    ): Result<String> {
        if (ciphertextBase64.isBlank() || ivBase64.isBlank() || peerPublicKeyBase64.isBlank()) {
            return Result.failure(IllegalArgumentException("Missing encrypted message payload"))
        }
        return runCatching {
            val myPair = getOrCreateIdentityKeyPair(myOwnerId)
            val peerPublicKey = decodePublicKey(peerPublicKeyBase64)
            val ciphertextBytes = decodeBase64(ciphertextBase64)
            val ivBytes = decodeBase64(ivBase64)

            val sharedSecret = deriveEcdhSecret(myPair.private, peerPublicKey)
            val aesKey = hkdfSha256(
                ikm = sharedSecret,
                salt = "$PROTOCOL_VERSION:$conversationId".toByteArray(StandardCharsets.UTF_8),
                info = "aes-256-gcm-chat".toByteArray(StandardCharsets.UTF_8),
                outputLength = AES_KEY_BYTES
            )
            try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                val keySpec = SecretKeySpec(aesKey, "AES")
                val gcmSpec = GCMParameterSpec(GCM_TAG_BITS, ivBytes)
                cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec)
                val aad = "$conversationId|$senderId".toByteArray(StandardCharsets.UTF_8)
                cipher.updateAAD(aad)
                val decrypted = cipher.doFinal(ciphertextBytes)
                String(decrypted, StandardCharsets.UTF_8)
            } finally {
                Arrays.fill(sharedSecret, 0.toByte())
                Arrays.fill(aesKey, 0.toByte())
            }
        }
    }

    private fun generateEcP256KeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec(EC_CURVE), secureRandom)
        return generator.generateKeyPair()
    }

    private fun deriveEcdhSecret(myPrivateKey: PrivateKey, peerPublicKey: PublicKey): ByteArray {
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(myPrivateKey)
        agreement.doPhase(peerPublicKey, true)
        return agreement.generateSecret()
    }

    private fun hkdfSha256(
        ikm: ByteArray,
        salt: ByteArray,
        info: ByteArray,
        outputLength: Int
    ): ByteArray {
        val macExtract = Mac.getInstance("HmacSHA256")
        val saltKey = SecretKeySpec(if (salt.isEmpty()) ByteArray(32) else salt, "HmacSHA256")
        macExtract.init(saltKey)
        val prk = macExtract.doFinal(ikm)

        val okm = ByteArray(outputLength)
        var t = ByteArray(0)
        var offset = 0
        var counter = 1
        while (offset < outputLength) {
            val macExpand = Mac.getInstance("HmacSHA256")
            macExpand.init(SecretKeySpec(prk, "HmacSHA256"))
            macExpand.update(t)
            macExpand.update(info)
            macExpand.update(counter.toByte())
            t = macExpand.doFinal()
            val toCopy = minOf(t.size, outputLength - offset)
            System.arraycopy(t, 0, okm, offset, toCopy)
            offset += toCopy
            counter++
        }
        Arrays.fill(prk, 0.toByte())
        return okm
    }

    private fun loadPersistedKeyPair(ownerId: String): KeyPair? {
        val appCtx = context?.applicationContext ?: return null
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pubB64 = prefs.getString("pub_$ownerId", null) ?: return null
        val privBlob = prefs.getString("priv_$ownerId", null) ?: return null
        val privIv = prefs.getString("priv_iv_$ownerId", null)
        return runCatching {
            val pubBytes = decodeBase64(pubB64)
            val privBytes = if (!privIv.isNullOrBlank()) {
                unwrapWithKeystore(decodeBase64(privBlob), decodeBase64(privIv))
            } else {
                decodeBase64(privBlob)
            }
            val kf = KeyFactory.getInstance("EC")
            val pubKey = kf.generatePublic(X509EncodedKeySpec(pubBytes))
            val privKey = kf.generatePrivate(PKCS8EncodedKeySpec(privBytes))
            Arrays.fill(privBytes, 0.toByte())
            KeyPair(pubKey, privKey)
        }.getOrNull()
    }

    private fun persistKeyPair(ownerId: String, keyPair: KeyPair) {
        val appCtx = context?.applicationContext ?: return
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pubB64 = encodeBase64(keyPair.public.encoded)
        val privBytes = keyPair.private.encoded
        val wrapped = runCatching { wrapWithKeystore(privBytes) }.getOrNull()
        prefs.edit().apply {
            putString("pub_$ownerId", pubB64)
            if (wrapped != null) {
                putString("priv_$ownerId", encodeBase64(wrapped.first))
                putString("priv_iv_$ownerId", encodeBase64(wrapped.second))
            } else {
                putString("priv_$ownerId", encodeBase64(privBytes))
                remove("priv_iv_$ownerId")
            }
        }.apply()
        Arrays.fill(privBytes, 0.toByte())
    }

    private fun getOrCreateMasterWrapKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER)
        keyStore.load(null)
        (keyStore.getKey(MASTER_WRAP_ALIAS, null) as? SecretKey)?.let { return it }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            MASTER_WRAP_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun wrapWithKeystore(rawPrivateKey: ByteArray): Pair<ByteArray, ByteArray> {
        val wrapKey = getOrCreateMasterWrapKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, wrapKey)
        val ciphertext = cipher.doFinal(rawPrivateKey)
        return ciphertext to cipher.iv
    }

    private fun unwrapWithKeystore(ciphertext: ByteArray, iv: ByteArray): ByteArray {
        val wrapKey = getOrCreateMasterWrapKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, wrapKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }
}
