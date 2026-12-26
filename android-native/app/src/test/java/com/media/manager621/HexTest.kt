package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
class HexTest {
    @Test fun boundary(){
        val f=java.io.File.createTempFile("hex",".bin")
        try{
            f.writeBytes(ByteArray(1024)+byteArrayOf(-1))
            assertEquals(128,hexPage(f,0).lines().size)
            assertEquals("00000400  ff",hexPage(f,1024))
        }finally{f.delete()}
    }
}
