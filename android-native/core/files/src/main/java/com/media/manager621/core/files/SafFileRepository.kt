package com.media.manager621.core.files

import android.content.ContentResolver
import android.net.Uri
import androidx.documentfile.provider.DocumentFile

/**
 * Provider-backed operations: no MANAGE_EXTERNAL_STORAGE permission required.
 * Calls may block and must be invoked on a worker thread for large operations.
 */
class SafFileRepository(private val resolver: ContentResolver) {
    fun children(folder: DocumentFile): List<DocumentFile> =
        folder.listFiles().sortedWith(
            compareByDescending<DocumentFile> { it.isDirectory }
                .thenBy { it.name?.lowercase() ?: "" }
        )

    fun createDirectory(parent: DocumentFile, name: String): DocumentFile {
        FileSafety.requireSafeLeafName(name)
        require(parent.findFile(name) == null) { "Name already exists" }
        return requireNotNull(parent.createDirectory(name)) { "Folder creation denied" }
    }

    fun createFile(parent: DocumentFile, mime: String, name: String): DocumentFile {
        FileSafety.requireSafeLeafName(name)
        require(parent.findFile(name) == null) { "Name already exists" }
        return requireNotNull(parent.createFile(mime, name)) { "File creation denied" }
    }

    fun rename(file: DocumentFile, name: String): Boolean {
        FileSafety.requireSafeLeafName(name)
        return file.renameTo(name)
    }

    fun delete(file: DocumentFile): Boolean = file.delete()

    fun copyFolder(source: DocumentFile, parent: DocumentFile, name: String, tick: () -> Unit) {
        FileSafety.requireSafeLeafName(name)
        require(parent.findFile(name) == null)
        val temp = createDirectory(parent,"transfer-" + java.util.UUID.randomUUID())
        try {
            val visited = HashSet<String>()
            fun id(d: DocumentFile) = d.uri.authority + ":" + android.provider.DocumentsContract.getDocumentId(d.uri)
            fun copy(src: DocumentFile, dst: DocumentFile, depth: Int) {
                tick()
                require(depth < 128 && id(src) != id(parent) && id(src) != id(temp) && visited.add(id(src))) {
                    "Choose a destination outside this folder"
                }
                require(src.canRead())
                for (entry in src.listFiles()) {
                    val child = requireNotNull(entry.name)
                    if (entry.isDirectory) copy(entry,createDirectory(dst,child),depth+1)
                    else copyFile(entry.uri,dst,child,entry.type ?: "application/octet-stream",tick)
                }
            }
            copy(source,temp,0)
            tick()
            check(parent.findFile(name) == null && temp.renameTo(name))
        } catch (e: Exception) { temp.delete(); throw e }
    }

    fun copyFile(source: Uri, parent: DocumentFile, name: String, mime: String, tick: () -> Unit = {}) {
        FileSafety.requireSafeLeafName(name)
        require(parent.findFile(name) == null)
        val temp = createFile(parent,mime,"transfer-" + java.util.UUID.randomUUID())
        try {
            requireNotNull(resolver.openInputStream(source)).use { input ->
                requireNotNull(resolver.openOutputStream(temp.uri)).use { output ->
                    val buf = ByteArray(65536)
                    while (true) {
                        tick()
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf,0,n)
                    }
                    output.flush()
                }
            }
            fun digest(uri: Uri) = AtomicFiles.digest(requireNotNull(resolver.openInputStream(uri)))
            require(digest(source) == digest(temp.uri)) { "Verification failed" }
            tick()
            check(parent.findFile(name) == null && temp.renameTo(name)) { "Provider cannot commit this transfer" }
        } catch (e: Exception) { temp.delete(); throw e }
    }
}
