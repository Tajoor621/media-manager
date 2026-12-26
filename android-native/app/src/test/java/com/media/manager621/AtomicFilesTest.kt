package com.media.manager621
import com.media.manager621.core.files.AtomicFiles
import org.junit.Test
import org.junit.Assert.*
import java.io.*

class AtomicFilesTest {
    @Test fun interruptedWrites() {
        val dir = java.nio.file.Files.createTempDirectory("atomic").toFile()
        try {
            val original = File(dir,"source").apply { writeText("original") }
            val target = File(dir,"target")
            var ticks = 0
            assertTrue(runCatching { AtomicFiles.copy(original,target,true) { if (++ticks == 2) throw IOException() } }.isFailure)
            assertTrue(runCatching { AtomicFiles.save(original) { it.write(1); throw IOException() } }.isFailure)
            assertEquals("original",original.readText())
            assertEquals(1,dir.list()!!.size)
            AtomicFiles.copy(original,target,true)
            assertEquals("original",target.readText())
            assertFalse(original.exists())
        } finally { dir.deleteRecursively() }
    }
}
