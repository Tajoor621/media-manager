package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
class LocationTreeTest {
    @Test fun identity(){
        assertNotEquals(volumeKey(false,"AAAA","SD"),volumeKey(false,"BBBB","SD"))
        assertFalse(activeGrant("old",emptySet()))
        assertTrue(activeGrant("new",setOf("new")))
    }
    @Test fun emptyFolderAndLinks(){
        val dir=java.nio.file.Files.createTempDirectory("tree").toFile()
        try{
            val empty=dir.resolve("empty").apply{mkdir()}
            java.nio.file.Files.createSymbolicLink(dir.resolve("loop").toPath(),dir.toPath())
            assertEquals(listOf(empty),pageChildren(dir,0,false){})
            assertTrue(pageChildren(empty,0,false){}.isEmpty())
            assertEquals(dir.canonicalFile,containingVolume(empty.resolve(".."),listOf(dir)))
        } finally {dir.resolve("loop").delete();dir.deleteRecursively()}
    }
    @Test fun grantPageBoundary(){
        var index=0
        val page=readPage(64){if(index<150)index++ else null}
        assertEquals(65,page.size)
        assertEquals(64,page.first())
        assertEquals(128,page.last())
        assertTrue(readPage<Int>(0){null}.isEmpty())
    }
}
