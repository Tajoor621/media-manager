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
        button("Restore passphrase backup · up to 12 MiB"){ importPicker.launch(arrayOf("*/*")) }
        readForScreen({ vault.list() }) { names ->
        for (name in names) {
            button("🔒 ${name.removeSuffix(".vault")}") {
                AlertDialog.Builder(this).setTitle("Private encrypted file")
                    .setItems(arrayOf("Show text preview (small UTF-8 files)", "Delete encrypted copy","Export with passphrase · up to 12 MiB")) { _, which ->
                        if(which==2){exportEntry=name;exportPicker.launch("entry.mm621")} else if (which == 0) {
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

internal fun MainActivity.portable(uri:Uri,name:String?){
    val field=EditText(this).apply{inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD}
    AlertDialog.Builder(this).setTitle("Backup passphrase · 12+ characters")
        .setView(field).setNegativeButton("Cancel",null).setPositiveButton("Continue"){_,_->
            val password=field.text.toString().toCharArray()
            field.text.clear()
            if(password.size<12){error("Use at least 12 characters");return@setPositiveButton}
            authorizeVault(name){cipher->
                if(name!=null){
                    val plain=vault.decryptToMemory(name,cipher)
                    val bytes=try{PortableVault.seal(plain,password)}finally{plain.fill(0)}
                    requireNotNull(contentResolver.openOutputStream(uri,"wt")).use{it.write(bytes)}
                }else{
                    val data=requireNotNull(contentResolver.openInputStream(uri)).use {input->
                        val out=java.io.ByteArrayOutputStream()
                        val buf=ByteArray(65536)
                        while(true){
                            checkpoint()
                            val n=input.read(buf)
                            if(n<0)break
                            require(out.size()+n<=PortableVault.LIMIT+52)
                            out.write(buf,0,n)
                        }
                        out.toByteArray()
                    }
                    val plain=PortableVault.open(data,password)
                    try{vault.importStream(plain.inputStream(),"restored",requireNotNull(cipher))}finally{plain.fill(0)}
                }
                runOnUiThread {if(unlocked && !isDestroyed){toast("Backup operation complete");showVault()}}
            }
        }.show()
}
