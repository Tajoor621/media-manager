package com.media.manager621
import org.junit.Test
import org.junit.Assert.*

class VaultPolicyTest {
    @Test fun fallbackRetainsAuthentication() {
        val calls = mutableListOf<Boolean>()
        VaultPolicy.provision(true) { calls.add(it); if (it) throw java.security.ProviderException() }
        assertEquals(listOf(true,false), calls)
        assertTrue(VaultPolicy.status(true,false).contains("biometric"))
        assertTrue(VaultPolicy.status(true,true).startsWith("StrongBox"))
    }
}
