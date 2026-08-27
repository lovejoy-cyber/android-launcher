package com.lovejoy.launcher

import android.os.Bundle
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat

class VaultActivity : AppCompatActivity() {

    private lateinit var contentField: EditText
    private lateinit var statusText: TextView
    private lateinit var saveButton: TextView
    private lateinit var closeButton: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_vault)

        contentField = findViewById(R.id.vaultContent)
        statusText = findViewById(R.id.vaultStatus)
        saveButton = findViewById(R.id.vaultSaveButton)
        closeButton = findViewById(R.id.vaultCloseButton)

        closeButton.setOnClickListener { finish() }
        saveButton.setOnClickListener { requestSave() }

        val canAuth = BiometricManager.from(this)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)

        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            statusText.text = "root@lovejoy:~/vault# no fingerprint enrolled — vault disabled"
            saveButton.isEnabled = false
            return
        }

        if (CryptoVault.hasStoredData(this)) {
            requestUnlock()
        } else {
            statusText.text = "root@lovejoy:~/vault# empty — write a note, SAVE will encrypt it"
            contentField.isEnabled = true
            contentField.hint = "type your note…"
        }
    }

    private fun requestUnlock() {
        val cipher = try {
            CryptoVault.buildDecryptCipher(this)
        } catch (e: KeyPermanentlyInvalidatedException) {
            handleKeyInvalidated()
            return
        }

        if (cipher == null) {
            statusText.text = "root@lovejoy:~/vault# no stored data"
            contentField.isEnabled = true
            return
        }

        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val authedCipher = result.cryptoObject?.cipher ?: return
                    val plaintext = try {
                        CryptoVault.decryptStored(this@VaultActivity, authedCipher)
                    } catch (e: Exception) {
                        null
                    }
                    contentField.setText(plaintext.orEmpty())
                    contentField.isEnabled = true
                    statusText.text = "root@lovejoy:~/vault# unlocked (hardware key verified)"
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    statusText.text = "root@lovejoy:~/vault# auth error: $errString"
                }

                override fun onAuthenticationFailed() {
                    statusText.text = "root@lovejoy:~/vault# fingerprint not recognized"
                }
            }
        )

        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Lovejoy Vault")
                .setSubtitle("Fingerprint required — key never leaves secure hardware")
                .setNegativeButtonText("Cancel")
                .build(),
            BiometricPrompt.CryptoObject(cipher)
        )
    }

    private fun requestSave() {
        val cipher = try {
            CryptoVault.buildEncryptCipher()
        } catch (e: KeyPermanentlyInvalidatedException) {
            handleKeyInvalidated()
            return
        }

        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val authedCipher = result.cryptoObject?.cipher ?: return
                    CryptoVault.encryptAndPersist(
                        this@VaultActivity,
                        authedCipher,
                        contentField.text.toString()
                    )
                    statusText.text = "root@lovejoy:~/vault# saved — AES-256/GCM, hardware key"
                    Toast.makeText(this@VaultActivity, "Vault encrypted & saved", Toast.LENGTH_SHORT).show()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    statusText.text = "root@lovejoy:~/vault# save cancelled: $errString"
                }

                override fun onAuthenticationFailed() {
                    statusText.text = "root@lovejoy:~/vault# fingerprint not recognized"
                }
            }
        )

        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Encrypt & Save")
                .setSubtitle("Fingerprint required to write to the vault")
                .setNegativeButtonText("Cancel")
                .build(),
            BiometricPrompt.CryptoObject(cipher)
        )
    }

    /**
     * Android invalidates the Keystore key if the fingerprint enrollment changed
     * (new print added/removed) since it can no longer guarantee only you can
     * unlock it - this is the OS protecting you, not a bug. Only correct move is
     * a clean reset, never silently bypassing it.
     */
    private fun handleKeyInvalidated() {
        CryptoVault.wipe(this)
        statusText.text = "root@lovejoy:~/vault# biometrics changed — vault reset for security"
        contentField.setText("")
        contentField.isEnabled = true
        contentField.hint = "type your note…"
    }
}
