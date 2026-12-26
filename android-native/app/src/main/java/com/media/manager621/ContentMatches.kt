package com.media.manager621
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest

internal fun contentMatches(files: List<File>): List<List<File>> {
    var groups = files.filter { it.isFile && !it.name.startsWith(".mm-trash-") }.groupBy { it.length() }.values.toList()
    for (partial in listOf(true,false)) groups = groups.filter { it.size > 1 }.flatMap { group ->
        group.groupBy { file ->
            val hash = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(65536)
            RandomAccessFile(file,"r").use { input ->
                fun chunk(): Boolean {
                    val n = input.read(buf)
                    if (n > 0) hash.update(buf,0,n)
                    return n > 0
                }
                if (partial) { chunk(); input.seek((input.length()-65536).coerceAtLeast(0L)); chunk() }
                else while (chunk()) { if (Thread.currentThread().isInterrupted) throw java.io.InterruptedIOException() }
            }
            hash.digest().contentToString()
        }.values
    }
    return groups.filter { it.size > 1 }
}
