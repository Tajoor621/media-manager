package com.media.manager621
import org.junit.Assert.*
import org.junit.Test
class TrashTest {
    @Test fun nestedScanAndCancel() {
        val root = java.nio.file.Files.createTempDirectory("nested").toFile()
        try {
            val dir = root.resolve("folder").apply { mkdir() }
            dir.resolve("file").writeText("abc")
            assertEquals(3 to 3L,treeSummary(root){})
            assertTrue(runCatching { treeSummary(root) { throw java.io.InterruptedIOException() } }.isFailure)
            assertEquals("abc",dir.resolve("file").readText())
        } finally { root.deleteRecursively() }
    }
}
