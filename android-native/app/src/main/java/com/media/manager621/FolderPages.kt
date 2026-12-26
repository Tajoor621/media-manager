package com.media.manager621
import java.io.File
import java.nio.file.Files

internal data class DiskRow(val file: File, val directory: Boolean, val size: Long)
internal inline fun diskPages(folder: File, hidden: Boolean, filter: String, page: (List<DiskRow>)->Unit) {
    Files.newDirectoryStream(folder.toPath()).use { stream ->
        stream.asSequence().filter { path ->
            val name = path.fileName.toString()
            (hidden || !name.startsWith(".")) && name.contains(filter,ignoreCase=true) && !Files.isSymbolicLink(path)
        }.map { path ->
            val file = path.toFile()
            DiskRow(file,file.isDirectory,file.length())
        }.chunked(128).forEach(page)
    }
}
