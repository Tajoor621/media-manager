package com.media.manager621

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.provider.DocumentsContract
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.FragmentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import java.util.concurrent.Executor

import android.util.Log

internal fun MainActivity.showVault() {
        if (!unlocked) { unlock(); return }
        layout("Private Vault • encrypted")
        note("Vault entries are AES-256-GCM encrypted private copies. Originals remain on device. Hide/unhide is NOT encryption.")
        button("← Back to file manager") { openHome() }
        button("Import file into encrypted Vault") { vaultPicker.launch(arrayOf("*/*")) }
        readForScreen({ vault.list() }) { names ->
        for (name in names) {
            button("🔒 ${name.removeSuffix(".vault")}") {
                AlertDialog.Builder(this).setTitle("Private encrypted file")
                    .setItems(arrayOf("Show text preview (small UTF-8 files)", "Delete encrypted copy")) { _, which ->
                        if (which == 0) {
                            authorizeVault(name) { cipher ->
                                val text = vault.decryptToMemory(name,cipher).toString(Charsets.UTF_8)
                                runOnUiThread {
                                    if (unlocked && !isDestroyed) AlertDialog.Builder(this).setTitle("Decrypted text preview")
                                        .setMessage(text.take(12_000)).setPositiveButton("Close", null).show()
                                }
                            }
                        } else {
                            AlertDialog.Builder(this).setTitle("Delete encrypted copy?")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Delete") { _, _ ->
                                    changeFile({check(vault.delete(name))}) { showVault() }
                                }.show()
                        }
                    }.show()
            }
        }
        }
    }
internal fun MainActivity.importAuthenticated(uri: Uri) {
    authorizeVault(null) { cipher ->
        val name = DocumentFile.fromSingleUri(this, uri)?.name ?: "imported"
        vault.import(uri,name,requireNotNull(cipher))
        runOnUiThread { if (unlocked && !isDestroyed) showVault() }
    }
}

private fun MainActivity.authorizeVault(name: String?, action: (javax.crypto.Cipher?) -> Unit) {
    if (!unlocked || !biometricAvailable()) {
        error("Enroll a strong biometric in Android settings before using the vault.")
        return
    }
    fun perform(cipher: javax.crypto.Cipher?) {
        if (!unlocked || isDestroyed) return
        fileJob {
            try { action(cipher) }
            catch (e: Exception) { runOnUiThread { if (!isDestroyed) error(e.message ?: VaultPolicy.recovery) } }
        }
    }
    if (name != null && !name.startsWith("v2_")) {
        authenticateBiometric { perform(null) }
        return
    }
    listingExecutor.execute {
        try {
            val cipher = vault.prepare(name)
            runOnUiThread {
                if (!unlocked || isDestroyed) return@runOnUiThread
                val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            result.cryptoObject?.cipher?.let { perform(it) }
                        }
                    })
                prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("Authorize vault operation")
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                    .setNegativeButtonText("Cancel").build(), BiometricPrompt.CryptoObject(cipher))
            }
        } catch (_: Exception) { runOnUiThread { if (!isDestroyed) error(VaultPolicy.recovery) } }
    }
}
