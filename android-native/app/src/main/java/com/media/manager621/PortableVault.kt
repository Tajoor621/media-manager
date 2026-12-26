package com.media.manager621

import javax.crypto.*
import javax.crypto.spec.*
import java.security.SecureRandom

internal object PortableVault {
    const val LIMIT=12*1024*1024
    private val magic="MM621P01".toByteArray()
    private fun cipher(mode:Int,password:CharArray,salt:ByteArray,iv:ByteArray):Cipher {
        val spec=PBEKeySpec(password,salt,600000,256)
        val key=try {SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded}
            finally {spec.clearPassword();password.fill(0.toChar())}
        return try { Cipher.getInstance("AES/GCM/NoPadding").apply{
            init(mode,SecretKeySpec(key,"AES"),GCMParameterSpec(128,iv))
            updateAAD(magic)
        }} finally {key.fill(0)}
    }
    fun seal(data:ByteArray,password:CharArray):ByteArray {
        require(data.size<=LIMIT && password.size>=12)
        val random=SecureRandom()
        val salt=ByteArray(16).also(random::nextBytes)
        val iv=ByteArray(12).also(random::nextBytes)
        return magic+salt+iv+cipher(Cipher.ENCRYPT_MODE,password,salt,iv).doFinal(data)
    }
    fun open(data:ByteArray,password:CharArray):ByteArray {
        require(data.size in 52..LIMIT+52 && data.copyOf(8).contentEquals(magic))
        return cipher(Cipher.DECRYPT_MODE,password,data.copyOfRange(8,24),data.copyOfRange(24,36)).doFinal(data,36,data.size-36)
    }
}
