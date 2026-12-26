package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
import com.media.manager621.core.files.AtomicFiles
class JobProgressTest {
    @Test fun cancelAndCleanUp() {
        val dir = java.nio.file.Files.createTempDirectory("jobs").toFile()
        try {
            val reports = mutableListOf<Long>()
            val job = JobProgress({ reports.isNotEmpty() }) { reports.add(it) }
            val original = dir.resolve("source").apply { writeText("keep") }
            val result = runCatching { AtomicFiles.copy(original,dir.resolve("dest"),true,job::advance) }
            assertTrue(result.exceptionOrNull() is java.io.InterruptedIOException)
            assertEquals(listOf(1L),reports)
            assertEquals("keep",original.readText())
            assertEquals(1,dir.list()!!.size)
        } finally { dir.deleteRecursively() }
    }
}
