package com.securevault.app.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.*
import java.security.spec.ECGenParameterSpec
import javax.crypto.*
import javax.crypto.spec.*
import java.security.KeyStore

object CryptoEngine {

    private const val KEYSTORE        = "AndroidKeyStore"
    private const val MASTER_KEY      = "SV_AES_Master_v8"
    private const val AES_TRANSFORM   = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS    = 128
    private const val GCM_IV_BYTES    = 12
    private const val SALT_BYTES      = 32
    private const val HMAC_BYTES      = 64
    private const val PBKDF2_ITER     = 600_000
    private const val PBKDF2_KEY_BITS = 256
    private const val FORMAT_VERSION  = 0x08.toByte()

    private val MAGIC = byteArrayOf(0x53, 0x56, 0x38, 0x21) // SV8!

    fun getMasterKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getKey(MASTER_KEY, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply {
            init(
                KeyGenParameterSpec.Builder(
                    MASTER_KEY,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            )
        }.generateKey()
    }

    private fun computeHmac512(data: ByteArray): ByteArray {
        val seed = "SV8_HMAC_SEED_${MASTER_KEY}".toByteArray(Charsets.UTF_8)
        val key  = MessageDigest.getInstance("SHA-512").digest(seed)
        val mac  = Mac.getInstance("HmacSHA512")
        mac.init(SecretKeySpec(key, "HmacSHA512"))
        return mac.doFinal(data)
    }

    fun encrypt(plaintext: ByteArray): ByteArray {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(AES_TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, getMasterKey())
        cipher.updateAAD(salt)
        val ciphertext = cipher.doFinal(plaintext)
        val iv = cipher.iv
        val toSign = byteArrayOf(FORMAT_VERSION) + iv + salt + ciphertext
        val hmac = computeHmac512(toSign)
        return MAGIC + byteArrayOf(FORMAT_VERSION) + iv + salt + hmac + ciphertext
    }

    fun decrypt(data: ByteArray): ByteArray {
        val minLen = MAGIC.size + 1 + GCM_IV_BYTES + SALT_BYTES + HMAC_BYTES + 16
        if (data.size < minLen)
            throw SecurityException("Vault file too small — corrupted. Please re-import.")
        val magic = data.sliceArray(0..3)
        if (!magic.contentEquals(MAGIC))
            throw SecurityException("Invalid vault file. Delete this entry and re-import the APK.")
        val version = data[4]
        if (version != FORMAT_VERSION)
            throw SecurityException("Unsupported vault version: $version. Please update SecureVault.")
        var offset = 5
        val iv         = data.sliceArray(offset until offset + GCM_IV_BYTES);  offset += GCM_IV_BYTES
        val salt       = data.sliceArray(offset until offset + SALT_BYTES);    offset += SALT_BYTES
        val storedHmac = data.sliceArray(offset until offset + HMAC_BYTES);    offset += HMAC_BYTES
        val ciphertext = data.sliceArray(offset until data.size)
        val toSign       = byteArrayOf(FORMAT_VERSION) + iv + salt + ciphertext
        val computedHmac = computeHmac512(toSign)
        if (!MessageDigest.isEqual(storedHmac, computedHmac))
            throw SecurityException("HMAC-SHA512 FAILED — file has been tampered with!")
        return try {
            val cipher = Cipher.getInstance(AES_TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, getMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(salt)
            cipher.doFinal(ciphertext)
        } catch (e: AEADBadTagException) {
            throw SecurityException("Decryption failed — file corrupted or from different device.")
        } catch (e: Exception) {
            throw SecurityException("Could not decrypt. Delete and re-import. (${e.message})")
        }
    }

    fun computeApkFingerprint(data: ByteArray): ApkFingerprint {
        val sha256     = MessageDigest.getInstance("SHA-256").digest(data)
        val sha512     = MessageDigest.getInstance("SHA-512").digest(data)
        val md5        = MessageDigest.getInstance("MD5").digest(data)
        val doubleHash = MessageDigest.getInstance("SHA-256").digest(sha256 + sha512)
        return ApkFingerprint(
            sha256 = sha256.toHex(), sha512 = sha512.toHex(),
            md5 = md5.toHex(), doubleHash = doubleHash.toHex(), size = data.size.toLong()
        )
    }

    fun deriveKey(password: CharArray, salt: ByteArray): SecretKey {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA512")
        val spec    = PBEKeySpec(password, salt, PBKDF2_ITER, PBKDF2_KEY_BITS)
        val raw     = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(raw, "AES")
    }

    fun generateSalt() = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

    fun generateEcKeyPair(): KeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), SecureRandom())
        return kpg.generateKeyPair()
    }

    fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }

    data class ApkFingerprint(
        val sha256: String, val sha512: String,
        val md5: String, val doubleHash: String, val size: Long
    )
}
