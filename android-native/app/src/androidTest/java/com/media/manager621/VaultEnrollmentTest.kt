package com.media.manager621

import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Two-phase check on a disposable test profile. Never run enrollment changes on a production vault. */
class VaultEnrollmentTest {
    @Test fun enrollmentInvalidatesKey() {
        val phase = InstrumentationRegistry.getArguments().getString("enrollmentPhase")
        assumeTrue(phase == "before" || phase == "after")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val vault = Vault(context)
        val prefs = context.getSharedPreferences("enrollment-test",0)
        if (phase == "before") {
            vault.prepare(null)
            assertTrue(prefs.edit().putStringSet("entries",vault.list().toSet()).commit())
        } else {
            assertTrue(prefs.contains("entries"))
            val failure = runCatching { vault.prepare(null) }.exceptionOrNull()
            assertTrue(generateSequence(failure) { it.cause }.any { it is KeyPermanentlyInvalidatedException })
            assertEquals(prefs.getStringSet("entries",emptySet()),vault.list().toSet())
        }
    }
}
