package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
import java.net.URI
class RemoteOriginTest {
    @Test fun restrictMediaOrigin() {
        val base=URI("https://nas:888/root.xml")
        assertEquals("/video",sameOrigin(base,"/video").path)
        listOf("//other/file","https://nas:999/file","http://nas:888","https://user@nas:888").forEach {
            assertTrue(runCatching {sameOrigin(base,it)}.isFailure)
        }
    }
}
