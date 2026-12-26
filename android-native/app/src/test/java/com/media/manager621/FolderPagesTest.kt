package com.media.manager621
import org.junit.Test
import org.junit.Assert.assertEquals
class FolderPagesTest {
    @Test fun noTruncation() {
        val dir = java.nio.file.Files.createTempDirectory("pages").toFile()
        try {
            repeat(1501) { dir.resolve("entry-$it").createNewFile() }
            val pages = mutableListOf<Int>()
            diskPages(dir,true,"") { pages.add(it.size) }
            assertEquals(1501,pages.sum())
            assertEquals(128,pages.maxOrNull())
        } finally { dir.deleteRecursively() }
    }
}
