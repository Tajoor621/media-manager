package com.media.manager621
import org.junit.Assert.*
import org.junit.Test
class UsageTest {
    @Test fun largestAndCancel(){
        val root=java.nio.file.Files.createTempDirectory("usage").toFile()
        try {
            repeat(101){root.resolve("$it").writeBytes(ByteArray(it+1))}
            val result=scanSpace(root,0){}
            assertEquals(100,result.largest.size)
            assertEquals(101L,result.largest.first().bytes)
            assertTrue(runCatching {scanSpace(root,0){throw java.io.InterruptedIOException()}}.isFailure)
        } finally {root.deleteRecursively()}
    }
}
