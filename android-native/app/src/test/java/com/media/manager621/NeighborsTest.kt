package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
class NeighborsTest {
    @Test fun navigation(){
        val folder=java.nio.file.Files.createTempDirectory("pictures").toFile()
        try{
            listOf("1.jpg","a.txt","b.jpg","c.png",".ignored.png").forEach{folder.resolve(it).createNewFile()}
            val pair=neighbors(folder.resolve("b.jpg"))
            assertEquals("1.jpg",pair[-1]?.name)
            assertEquals("c.png",pair[1]?.name)
            assertFalse(neighbors(folder.resolve("1.jpg")).containsKey(-1))
        }finally{folder.deleteRecursively()}
    }
}
