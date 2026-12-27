package com.media.manager621
import java.util.zip.*
import org.junit.Test
import org.junit.Assert.*
class ArchiveFilesTest {
    @Test fun selectedAndUnsafe() {
        val dir=java.nio.file.Files.createTempDirectory("archive").toFile()
        try {
            fun archive(key:String,path:String)=dir.resolve(key).apply {
                ZipOutputStream(outputStream()).use { zip ->
                    listOf(path,"omit").forEach { name ->
                        zip.putNextEntry(ZipEntry(name));zip.write(1);zip.closeEntry()
                    }
                }
            }
            val out=unpack(archive("sample.zip","a/b"),dir,setOf("a/b")){}
            assertTrue(out.resolve("a/b").isFile)
            assertFalse(out.resolve("omit").exists())
            val apk=archive("package.apk","classes.dex")
            assertEquals(listOf("classes.dex","omit"),archiveFiles(apk){members->members.map{it.name}})
            assertTrue(runCatching {unpack(archive("bad.zip","../unsafe"),dir,emptySet()){} }.isFailure)
        } finally {dir.deleteRecursively()}
    }
}
