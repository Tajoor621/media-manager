package com.media.manager621
import org.junit.Assert.*
import org.junit.Test
class AttemptsTest {
    @Test fun delaysAndReset() {
        var state = Attempts()
        for (seconds in listOf(30,60,300,900,3600,3600,3600,3600,3600,3600)) {
            val next = state.record(false,0)
            state = Attempts(next.failures,next.until)
            assertEquals(seconds*1000L,state.until)
            assertTrue(state.blocked(state.until-1))
        }
        assertTrue(state.blocked(Long.MAX_VALUE))
        assertEquals(Attempts(),state.record(true,0))
        assertFalse(Attempts.valid("111111"))
        assertFalse(Attempts.valid("12345"))
        assertTrue(Attempts.valid("234567"))
    }
}
