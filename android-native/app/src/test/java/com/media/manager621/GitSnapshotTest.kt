package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
class GitSnapshotTest {
    @Test fun looseFileAndBoundary(){
        val folder=java.nio.file.Files.createTempDirectory("git").toFile()
        try {
            val id="a".repeat(40)
            val file=folder.resolve(".git/objects/aa/"+id.drop(2))
            file.parentFile.mkdirs()
            java.util.zip.DeflaterOutputStream(file.outputStream()).use { it.write("blob 2\u0000hi".toByteArray()) }
            val git=GitSnapshot(folder)
            assertEquals("hi",String(git.read(id,"blob")))
            assertTrue(runCatching { git.read("../bad","blob") }.isFailure)
        } finally {folder.deleteRecursively()}
    }
}
