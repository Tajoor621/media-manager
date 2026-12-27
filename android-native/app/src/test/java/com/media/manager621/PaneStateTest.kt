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
    @Test fun independentArchives() {
        val root = File("/example")
        val panes = List(2) { PaneState(root).apply {
            archive = root.resolve("$it.zip")
            prefix = "one/two/"
            selected.add("one/two/sample.txt")
        } }
        panes[0].back()
        assertEquals("one/", panes[0].prefix)
        panes[0].back()
        panes[0].back()
        assertEquals(null, panes[0].archive)
        assertEquals(0, panes[0].selected.size)
        assertEquals("one/two/", panes[1].prefix)
        assertEquals(1, panes[1].selected.size)
    }
}
