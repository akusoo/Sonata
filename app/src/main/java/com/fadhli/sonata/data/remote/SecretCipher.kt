package com.fadhli.sonata.data.remote

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Base64 ciphertext and base64 IV, as stored in DataStore. Never the plain password. */
data class EncryptedSecret(
    val ciphertext: String,
    val iv: String,
)

/** Encrypts the server password. The Keystore implementation sits behind this interface so the rest is JVM-testable. */
interface SecretCipher {
    /** Encrypts [plaintext] with the app key, creating the key on first use. */
    fun encrypt(plaintext: String): EncryptedSecret

    /** The plaintext, or null when the key is gone or the ciphertext does not decrypt. Never throws. */
    fun decrypt(secret: EncryptedSecret): String?
}

/**
 * AES/GCM with a non-exportable key in the Android Keystore (alias [KEY_ALIAS]). The key never leaves the secure
 * hardware/TEE; DataStore only holds ciphertext and IV. After an auto-backup restore onto a new phone the key is not
 * there and [decrypt] returns null (the app then asks for the password again).
 */
class KeystoreSecretCipher : SecretCipher {

    override fun encrypt(plaintext: String): EncryptedSecret {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return EncryptedSecret(
            ciphertext = Base64.encodeToString(encrypted, Base64.NO_WRAP),
            iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP),
        )
    }

    override fun decrypt(secret: EncryptedSecret): String? = try {
        val key = existingKey() ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, Base64.decode(secret.iv, Base64.NO_WRAP)))
        String(cipher.doFinal(Base64.decode(secret.ciphertext, Base64.NO_WRAP)), Charsets.UTF_8)
    } catch (_: Exception) {
        // Wrong key, corrupt data, invalidated key, Keystore unavailable: all read as "no password".
        null
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun existingKey(): SecretKey? = keyStore().getKey(KEY_ALIAS, null) as? SecretKey

    @Synchronized
    private fun getOrCreateKey(): SecretKey {
        existingKey()?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    companion object {
        const val KEY_ALIAS = "sonata_server_password"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val TAG_BITS = 128
    }
}
