package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
class RetentionTest {
    @Test fun boundary(){
        val time=1000L
        val end=time+30L*86400000
        assertFalse(expiredTrash(time,30,end-1))
        assertTrue(expiredTrash(time,30,end))
        assertFalse(expiredTrash(time,-1,end))
    }
}
