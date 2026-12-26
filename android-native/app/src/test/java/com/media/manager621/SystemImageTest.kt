package com.media.manager621
import org.junit.Assert.*
import org.junit.Test
class SystemImageTest {
    @Test fun limitedRoots() {
        assertTrue(systemImagePath("/system/bin"))
        listOf("/data","/storage/emulated","/system/../data","/system/a;id").forEach { assertFalse(systemImagePath(it)) }
    }
}
