package com.media.manager621

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StorageBoundaryTest {
    private val primary = File("/storage/emulated/0")
    private val secondary = File("/storage/emulated/95")
    private val card = File("/storage/ABCD-1234")

    @Test fun mountedRootsAndTheirChildrenAreIndependent() {
        val roots = listOf(primary, secondary, card)
        for (root in roots) {
            assertEquals(root, containingVolume(root, roots))
            assertEquals(root, containingVolume(File(root, "DCIM/Camera"), roots))
        }
        assertNull(containingVolume(secondary, listOf(primary, card)))
        assertNull(containingVolume(card, listOf(primary)))
    }

    @Test fun parentAndSimilarPathsStayOutside() {
        val roots = listOf(primary, secondary)
        assertNull(containingVolume(File("/storage/emulated/950"), roots))
        assertNull(containingVolume(File(primary, "../10"), roots))
        assertNull(containingVolume(File("/storage/emulated"), roots))
    }

    @Test fun linkOutsideVolumeIsRejected() {
        val tmp = Files.createTempDirectory("storage-boundary")
        try {
            val root = Files.createDirectory(tmp.resolve("volume"))
            val link = Files.createSymbolicLink(root.resolve("outside"), tmp)
            assertNull(containingVolume(link.toFile(), listOf(root.toFile())))
        } finally {
            tmp.toFile().deleteRecursively()
        }
    }
}
