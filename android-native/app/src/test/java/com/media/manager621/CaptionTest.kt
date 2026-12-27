package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
class CaptionTest {
    @Test fun sidecars(){
        val folder=java.nio.file.Files.createTempDirectory("video").toFile()
        try{
            listOf("a.srt","a.vtt","b.srt","a.txt").forEach{folder.resolve(it).createNewFile()}
            assertEquals(listOf("a.srt","a.vtt"),captions(folder.resolve("a.mp4")).map{it.name})
        }finally{folder.deleteRecursively()}
    }
}
