package com.media.manager621
import org.junit.Assert.*
import org.junit.Test
class SystemImageTest {
    @Test fun limitedRoots() {
        assertTrue(systemImagePath("/system/bin"))
        listOf("/data","/storage/emulated","/system/../data","/system/a;id").forEach { assertFalse(systemImagePath(it)) }
    }
    @Test fun fallbackAndConsent(){
        var time=0L
        var probes=0
        val state=RootAvailability{time}
        assertFalse(state.check(false){probes++;true})
        assertEquals(0,probes)
        assertFalse(state.check(true){probes++;throw java.io.IOException()})
        assertFalse(state.check(true){probes++;true})
        assertEquals(1,probes)
        time+=60001
        assertTrue(state.check(true){true})
    }
    @Test fun command(){
        assertEquals(listOf("/system/bin/ls","-1Ap","--","/system/bin"),listingArgs("/system/bin",false))
        assertTrue(runCatching{listingArgs("/system/../data",true)}.isFailure)
        assertFalse(systemImagePath("/apex"))
        assertTrue(systemImagePath("/apex",true))
        assertEquals("'a'\\''b'",shellWord("a'b"))
        assertTrue(runCatching{shellWord("a\nb")}.isFailure)
    }
}
