package com.media.manager621

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.Assert.*

class PinPersistenceTest {
    @Test fun persistentGate() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test-lock-" + java.util.UUID.randomUUID()
        try {
            val first = PinSecurity(context,name)
            first.setPin("valid-test")
            assertFalse(first.verify("wrong"))
            val next = PinSecurity(context,name)
            assertTrue(next.attempts.blocked(System.currentTimeMillis()))
            assertFalse(next.verify("valid-test"))
            context.getSharedPreferences(name,0).edit().putLong("until",0).commit()
            assertTrue(next.verify("valid-test"))
            assertEquals(Attempts(),PinSecurity(context,name).attempts)
        } finally { context.deleteSharedPreferences(name) }
    }
}
