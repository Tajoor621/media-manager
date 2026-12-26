package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
class PortableVaultTest {
    @Test fun roundTrip(){
        val bytes="private".toByteArray()
        val key="multiple words for export"
        val sealed=PortableVault.seal(bytes,key.toCharArray())
        assertArrayEquals(bytes,PortableVault.open(sealed,key.toCharArray()))
        sealed[41]=(sealed[41].toInt() xor 1).toByte()
        assertTrue(runCatching {PortableVault.open(sealed,key.toCharArray())}.isFailure)
    }
}
