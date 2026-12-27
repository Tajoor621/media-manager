package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
class ShareTargetTest {
    @Test fun boundaries() {
        val root=java.nio.file.Files.createTempDirectory("share").toFile().canonicalFile
        try {
            root.resolve("docs").mkdir()
            java.nio.file.Files.createSymbolicLink(root.resolve("link").toPath(),root.parentFile!!.toPath())
            for(name in listOf("/file","link/file","../file",".secret","docs//file","docs/../other","docs/.mm-trash-old","docs\\file")){
                assertTrue(name,runCatching {shareTarget(root,name)}.isFailure)
            }
            assertEquals(root,shareTarget(root,""))
            assertEquals(root.resolve("docs/file"),shareTarget(root,"docs/file"))
        }finally{root.resolve("link").delete();root.deleteRecursively()}
    }
}
