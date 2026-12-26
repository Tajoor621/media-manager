package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
class OnlineStorageTest {
    @Test fun escapeSequences() { assertEquals("\u001b[A",terminalKey("↑")); assertEquals("\t",terminalKey("Tab")) }
    @Test fun pinnedKeys() {
        assertEquals(Trust.ASK,hostTrust(null,"new"))
        assertEquals(Trust.CHANGED,hostTrust("old","new"))
        assertEquals(Trust.MATCH,hostTrust("known","known"))
    }
    @Test fun endpointAndLeafRules() {
        assertTrue(endpointHost("nas.local"))
        assertFalse(endpointHost("nas:21\r\n"))
        assertFalse(remoteLeaf("../escape"))
        assertFalse(remoteLeaf("a\\b"))
        assertTrue(remoteLeaf("photo 2.jpg"))
    }
}
