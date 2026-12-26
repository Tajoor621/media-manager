package com.media.manager621
import org.junit.Test
import org.junit.Assert.assertEquals
class ContentMatchesTest {
    @Test fun differentMiddle() {
        val folder = java.nio.file.Files.createTempDirectory("duplicates").toFile()
        try {
            val edge = "a".repeat(65536)
            val files = listOf("a","b","c").map { folder.resolve(it).apply { writeText(edge+(if(it=="b") "Y" else "X")+edge) } }
            assertEquals(listOf(listOf(files.first(),files.last())),contentMatches(files))
        } finally { folder.deleteRecursively() }
    }
}
