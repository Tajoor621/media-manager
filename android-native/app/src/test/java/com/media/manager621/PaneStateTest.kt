package com.media.manager621
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
class PaneStateTest {
    @Test fun independentNavigation() {
        val root = File("/example")
        val a = PaneState(root)
        val b = PaneState(root)
        a.open(root.resolve("a"))
        b.open(root.resolve("b"))
        a.back()
        assertEquals(root,a.folder)
        assertEquals(root.resolve("b"),b.folder)
    }
}
