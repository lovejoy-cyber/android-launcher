package com.lovejoy.launcher

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The vault's encryption key never leaves the phone's secure hardware
 * (StrongBox / TEE where the device provides it - the S21 Ultra does).
 * setUserAuthenticationRequired(true) means the OS itself refuses to release
 * the key to this cipher unless a fingerprint was verified in the last few
 * seconds - the app cannot bypass this, it's enforced below the app layer.
 */
object CryptoVault {

    private const val KEYSTORE_ALIAS = "lovejoy_vault_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PREFS_NAME = "lovejoy_vault_prefs"
    private const val KEY_IV = "vault_iv"
    private const val KEY_CIPHERTEXT = "vault_ciphertext"

    fun hasStoredData(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.contains(KEY_CIPHERTEXT)
    }

    /** True if the key was invalidated (e.g. the user re-enrolled a fingerprint). */
    fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore"
        )
        val specBuilder = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        // StrongBox is a discrete secure element separate from the main CPU -
        // stronger isolation than the TEE alone. Not every device has one, so
        // this is opportunistic: fall back cleanly if unsupported.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            try {
                specBuilder.setIsStrongBoxBacked(true)
                keyGenerator.init(specBuilder.build())
                return keyGenerator.generateKey()
            } catch (e: Exception) {
                specBuilder.setIsStrongBoxBacked(false)
            }
        }

        keyGenerator.init(specBuilder.build())
        return keyGenerator.generateKey()
    }

    /** Cipher for a fresh encrypt operation - pass into BiometricPrompt.CryptoObject. */
    fun buildEncryptCipher(): Cipher {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        return cipher
    }

    /** Cipher for decrypting existing data - needs the IV that was stored alongside it. */
    fun buildDecryptCipher(context: Context): Cipher? {
        val iv = readIv(context) ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return cipher
    }

    /** Call only after BiometricPrompt reports success with this exact cipher instance. */
    fun encryptAndPersist(context: Context, authenticatedCipher: Cipher, plaintext: String) {
        val ciphertext = authenticatedCipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_IV, Base64.encodeToString(authenticatedCipher.iv, Base64.NO_WRAP))
            .putString(KEY_CIPHERTEXT, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            .apply()
    }

    /** Call only after BiometricPrompt reports success with this exact cipher instance. */
    fun decryptStored(context: Context, authenticatedCipher: Cipher): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(KEY_CIPHERTEXT, null) ?: return null
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        return String(authenticatedCipher.doFinal(bytes), Charsets.UTF_8)
    }

    /** Wipes the vault - used to recover cleanly if the Keystore key was invalidated. */
    fun wipe(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            keyStore.deleteEntry(KEYSTORE_ALIAS)
        } catch (e: Exception) {
            // nothing to delete, that's fine
        }
    }

    private fun readIv(context: Context): ByteArray? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val encoded = prefs.getString(KEY_IV, null) ?: return null
        return Base64.decode(encoded, Base64.NO_WRAP)
    }
}

/** Thrown up to the UI so it can offer a clean re-key instead of crashing. */
class VaultInvalidatedException(cause: KeyPermanentlyInvalidatedException) : Exception(cause)
