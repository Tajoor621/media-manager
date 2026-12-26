package com.media.manager621

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import android.util.Base64

/** Local PIN gate; it does not encrypt the vault key. */
class PinSecurity(context: Context, preferenceName: String = "mm621-lock") {
    private val prefs = context.getSharedPreferences(preferenceName, Context.MODE_PRIVATE)
    private val random = SecureRandom()
    val configured: Boolean get() = prefs.contains("hash")
    var biometricOnly: Boolean
        get() = prefs.getBoolean("biometric_only", false)
        set(value) { prefs.edit().putBoolean("biometric_only", value).apply() }
    val lockEnabled: Boolean get() = configured || biometricOnly
    private fun derive(pin: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin, salt, 210_000, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }
    fun setPin(pin: String) {
        require(Attempts.valid(pin)) { "Use 6–64 characters with at least two distinct characters" }
        val salt = ByteArray(32).also { random.nextBytes(it) }
        val hash = derive(pin.toCharArray(), salt)
        prefs.edit()
            .putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("hash", Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
    }
    fun clearLock() {
        prefs.edit().remove("hash").remove("salt").putBoolean("biometric_only", false).apply()
    }
    internal val attempts get() = Attempts(prefs.getInt("failures",0),prefs.getLong("until",0))
    private fun persist(state: Attempts) {
        check(prefs.edit().putInt("failures",state.failures).putLong("until",state.until).commit())
    }
    fun resetAttempts() = persist(Attempts())
    @Synchronized fun verify(pin: String): Boolean {
        val state = attempts
        if (state.blocked(System.currentTimeMillis())) return false
        if (!configured) return false
        val ok = try {
            val salt = Base64.decode(prefs.getString("salt", ""), Base64.NO_WRAP)
            val expected = Base64.decode(prefs.getString("hash", ""), Base64.NO_WRAP)
            MessageDigest.isEqual(expected, derive(pin.toCharArray(), salt))
        } catch (_: Exception) { false }
        persist(state.record(ok,System.currentTimeMillis()))
        return ok
    }
}
