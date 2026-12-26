package com.media.manager621

import android.content.Context
import android.net.Uri
import android.util.Log
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts private COPIES of imported files; originals are untouched.
 * The AES key is non-exportable and stored in Android Keystore.
 */
class Vault(private val context: Context) {
    private val root = File(context.filesDir, "vault").apply { mkdirs() }
    private val alias = "mm621-vault-v2"
    private fun store() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    @Synchronized
    private fun key(create: Boolean): javax.crypto.SecretKey {
        (store().getKey(alias, null) as? javax.crypto.SecretKey)?.let { return it }
        require(create && list().none { it.startsWith("v2_") }) { VaultPolicy.recovery }
        return VaultPolicy.provision(android.os.Build.VERSION.SDK_INT >= 28 &&
            context.packageManager.hasSystemFeature("android.hardware.strongbox_keystore")) { strong ->
            val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true)
                .setKeySize(256)
            if (strong && android.os.Build.VERSION.SDK_INT >= 28) spec.setIsStrongBoxBacked(true)
            KeyGenerator.getInstance("AES","AndroidKeyStore").apply { init(spec.build()) }.generateKey()
        }
    }

    fun status(): String {
        if (!store().containsAlias(alias)) return "Vault key created on first import · Strong biometric required"
        val info = javax.crypto.SecretKeyFactory.getInstance("AES","AndroidKeyStore")
            .getKeySpec(key(false), android.security.keystore.KeyInfo::class.java) as android.security.keystore.KeyInfo
        return VaultPolicy.status(info.isInsideSecureHardware, android.os.Build.VERSION.SDK_INT >= 31 &&
            info.securityLevel == KeyProperties.SECURITY_LEVEL_STRONGBOX)
    }

    fun prepare(name: String?): Cipher {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        if (name == null) cipher.init(Cipher.ENCRYPT_MODE, key(true))
        else {
            require(name == File(name).name && name.startsWith("v2_"))
            java.io.DataInputStream(File(root,name).inputStream()).use { input ->
                require(input.readInt() == 0x4d4d3631)
                val n = input.readUnsignedByte()
                require(n in 12..16)
                val nonce = ByteArray(n)
                input.readFully(nonce)
                cipher.init(Cipher.DECRYPT_MODE, key(false), GCMParameterSpec(128,nonce))
            }
        }
        return cipher
    }

    fun import(uri: Uri, originalName: String, cipher: Cipher): String {
        return importStream(requireNotNull(context.contentResolver.openInputStream(uri)),originalName,cipher)
    }
    fun importStream(stream:java.io.InputStream,originalName:String,cipher:Cipher):String {
        val safeName = originalName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(90)
        val file = File(root, "v2_${System.currentTimeMillis()}_${java.util.UUID.randomUUID()}_${safeName}.vault")
        try {
            stream.use { input ->
                requireNotNull(input) { "Cannot read selected file" }
                file.outputStream().use { output ->
                    // Header: magic (4 bytes), nonce length (1 byte), nonce, ciphertext and GCM tag.
                    output.write(byteArrayOf(0x4d, 0x4d, 0x36, 0x31))
                    output.write(cipher.iv.size)
                    output.write(cipher.iv)
                    javax.crypto.CipherOutputStream(output, cipher).use { encrypted ->
                        val buf = ByteArray(65536)
                        while (true) {
                            checkpoint()
                            val n = input.read(buf)
                            if (n < 0) break
                            encrypted.write(buf,0,n)
                        }
                    }
                }
            }
        } catch (error: Exception) {
            file.delete()
            throw error
        }
        return file.name
    }

    fun list(): List<String> = root.listFiles()
        ?.filter { it.isFile && it.name.endsWith(".vault") }
        ?.sortedByDescending { it.lastModified() }
        ?.map { it.name } ?: emptyList()

    fun decryptToMemory(name: String, authorized: Cipher?, maxBytes: Int = 12 * 1024 * 1024): ByteArray {
        require(!name.contains('/') && !name.contains('\\')) { "Invalid vault entry" }
        val file = File(root, name)
        require(file.canonicalFile.parentFile == root.canonicalFile) { "Invalid path" }
        require(file.length() <= maxBytes + 1024) { "File too large for memory preview" }
        return file.inputStream().use { input ->
            val header = ByteArray(4)
            require(input.read(header) == 4 && header.contentEquals(byteArrayOf(0x4d, 0x4d, 0x36, 0x31))) {
                "Invalid vault format"
            }
            val n = input.read()
            require(n in 12..16) { "Invalid nonce" }
            val iv = ByteArray(n)
            require(input.read(iv) == n) { "Truncated vault file" }
            val cipher = if (name.startsWith("v2_")) requireNotNull(authorized)
            else Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, store().getKey("mm621-vault-v1",null), GCMParameterSpec(128,iv))
            }
            return cipher.doFinal(input.readBytes()).also { require(it.size <= maxBytes) }
        }
    }

    fun delete(name: String): Boolean {
        require(!name.contains('/') && !name.contains('\\') && name.endsWith(".vault"))
        val file = File(root, name)
        require(file.canonicalFile.parentFile == root.canonicalFile)
        return file.delete()
    }
}
