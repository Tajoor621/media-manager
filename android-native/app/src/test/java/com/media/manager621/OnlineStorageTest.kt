package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
class OnlineStorageTest {
    @Test fun endpointAndLeafRules() {
        assertTrue(endpointHost("nas.local"))
        assertFalse(endpointHost("nas:21\r\n"))
        assertFalse(remoteLeaf("../escape"))
        assertFalse(remoteLeaf("a\\b"))
        assertTrue(remoteLeaf("photo 2.jpg"))
    }
}
