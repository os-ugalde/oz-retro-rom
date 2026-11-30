package cl.gakuto.kizuna.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts local secrets (FTP credentials JSON, API keys, Hub pairing token) using an AES-GCM key
 * stored in AndroidKeyStore (same cryptographic scheme as InternetArchiveAuthManager).
 *
 * Stored format: `enc:v1:<base64(12-byte-iv + ciphertext+tag)>`.
 * Legacy plain-text values (without prefix) pass through on read so callers can migrate them cleanly.
 */
object LocalSecretCipher {
    const val PREFIX = "enc:v1:"
    private const val KEY_ALIAS = "oz_retrorom_local_secrets_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12

    fun isEncrypted(stored: String?): Boolean = stored?.startsWith(PREFIX) == true

    /** Returns the encrypted string, or null when AndroidKeyStore is unavailable (e.g. JVM tests). */
    fun encryptOrNull(plain: String): String? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        PREFIX + Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }.getOrNull()

    /**
     * Decrypts [stored] or returns legacy plain-text values as-is.
     * Returns null if an encrypted payload cannot be decrypted (e.g. Keystore wiped).
     */
    fun decryptOrNull(stored: String): String? {
        if (!isEncrypted(stored)) return stored
        return runCatching {
            val payload = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
            require(payload.size > IV_BYTES)
            val iv = payload.copyOfRange(0, IV_BYTES)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(payload, IV_BYTES, payload.size - IV_BYTES), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }
}
