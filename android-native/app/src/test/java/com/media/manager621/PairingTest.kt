package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
class PairingTest {
    @Test fun singleUse(){
        val p=Pairing("12345678")
        assertFalse(p.accepts("Bearer null"))
        val key=p.pair("12345678")
        assertNull(p.pair("12345678"))
        assertTrue(p.accepts("Bearer $key"))
        assertFalse(p.accepts("Bearer bad"))
    }
    @Test fun locked(){val p=Pairing("abc");repeat(5){p.pair("a")};assertNull(p.pair("abc"))}
}
