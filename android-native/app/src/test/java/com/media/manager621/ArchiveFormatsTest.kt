package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
import java.io.File
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.EncryptionMethod

class ArchiveFormatsTest{
    private fun fixture(run:(File)->Unit){
        val dir=java.nio.file.Files.createTempDirectory("formats").toFile()
        try{run(dir)}finally{dir.deleteRecursively()}
    }
    @Test fun encryptedZip()=fixture {dir->
        val file=dir.resolve("private.zip")
        val password="fixture passphrase".toCharArray()
        val input=dir.resolve("résumé.txt").apply{writeText("sample")}
        ZipFile(file,password).use {zip->
            zip.addFile(input,ZipParameters().apply{isEncryptFiles=true;encryptionMethod=EncryptionMethod.AES})
        }
        assertTrue(runCatching{unpack(file,dir,emptySet()){}}.isFailure)
        val saved=unpack(file,dir,emptySet(),{},password,Limits(),Conflict.FAIL)
        assertEquals("sample",saved.resolve(input.name).readText())
    }
    @Test fun nestedSplitAndStreaming()=fixture{dir->
        val input=dir.resolve("nested.zip")
        ZipFile(input).use{it.addFile(dir.resolve("data").apply{writeBytes(java.util.Random(7).let{r->ByteArray(200000).also(r::nextBytes)})})}
        val file=dir.resolve("bundle.7z")
        writeSeven(listOf(input),file)
        val data=file.readBytes()
        val first=dir.resolve("bundle.7z.001").apply{writeBytes(data.copyOfRange(0,8192))}
        dir.resolve("bundle.7z.002").writeBytes(data.copyOfRange(8192,data.size))
        val output=unpack(first,dir,emptySet()){}
        assertEquals("data",archiveFiles(output.resolve(input.name)){it.single().name})
    }
    @Test fun crcFailure()=fixture{dir->
        val file=dir.resolve("sample.zip")
        val input=dir.resolve("sample.txt").apply{writeText("fixture")}
        ZipFile(file).use{it.addFile(input)}
        val bytes=file.readBytes()
        val index=(0..bytes.size-4).first{bytes[it]==80.toByte() && bytes[it+1]==75.toByte() && bytes[it+2]==1.toByte() && bytes[it+3]==2.toByte()}
        bytes[index+16]=(bytes[index+16].toInt() xor 1).toByte()
        file.writeBytes(bytes)
        assertTrue(runCatching{unpack(file,dir,emptySet()){}}.isFailure)
        assertFalse(dir.resolve("sample extracted").exists())
        assertFalse(dir.list()!!.any{it.startsWith(".unpack-")})
    }
}
