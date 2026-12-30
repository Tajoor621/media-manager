package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
import java.io.File

class NavigationTest{
    @Test fun forwardAndSelections(){
        val root=File("/example")
        val p=PaneState(root)
        p.marked.add(root.resolve("file"))
        p.open(root.resolve("sub"));p.back();p.forward()
        assertEquals("sub",p.folder.name)
        p.back();p.open(root.resolve("new"));p.forward()
        assertEquals("new",p.folder.name)
        assertEquals(1,p.marked.size)
    }
    @Test fun bindings(){
        assertTrue(validBindings(listOf("alt+1","ctrl+1","-","-"),4))
        assertFalse(validBindings(listOf("ctrl+a","ctrl+a"),2))
        assertFalse(validBindings(listOf("alt+f"),2))
    }
    @Test fun boundedPerDrive(){
        val root=java.nio.file.Files.createTempDirectory("cache").toFile()
        try{
            val a=root.resolve("one").apply{mkdir()}
            val b=root.resolve("two").apply{mkdir()}
            val old=a.resolve("old").apply{writeBytes(ByteArray(20));setLastModified(100000L)}
            val fresh=a.resolve("fresh").apply{writeBytes(ByteArray(20))}
            val other=b.resolve("old").apply{writeBytes(ByteArray(20))}
            trimCache(a,32,24)
            assertFalse(old.exists());assertTrue(fresh.exists());assertTrue(other.exists())
        }finally{root.deleteRecursively()}
    }
    @Test fun untrustedProviderNames(){
        assertEquals("one.ZIP",archiveCacheName("one.ZIP"))
        for(name in listOf("../bad.zip","/file.7z","a\\b.rar","unknown.bin")){
            assertTrue(runCatching{archiveCacheName(name)}.isFailure)
        }
    }
}
