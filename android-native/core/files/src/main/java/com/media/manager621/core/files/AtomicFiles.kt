package com.media.manager621.core.files

import java.io.*
import java.nio.file.Files
import java.nio.file.StandardCopyOption.*
import java.security.MessageDigest

object AtomicFiles {
    fun digest(input: InputStream): Pair<Long,String?> = input.use {
        val md = MessageDigest.getInstance("SHA-256")
        var total = 0L
        val buf = ByteArray(65536)
        while (true) {
            val n = it.read(buf)
            if (n < 0) break
            total += n
            if (total <= 512L*1024*1024) md.update(buf,0,n)
        }
        total to if (total <= 512L*1024*1024) md.digest().contentToString() else null
    }
    fun save(target: File, writer: (OutputStream)->Unit) {
        val temp = File.createTempFile(".edit", ".tmp", requireNotNull(target.parentFile))
        try {
            temp.outputStream().use { writer(it); it.flush(); it.fd.sync() }
            Files.move(temp.toPath(),target.toPath(),ATOMIC_MOVE,REPLACE_EXISTING)
        } finally { temp.delete() }
    }
    fun copy(source: File, target: File, move: Boolean = false, tick: ()->Unit = {}) {
        require(!target.exists() && !target.canonicalFile.toPath().startsWith(source.canonicalFile.toPath()))
        val temp = File(target.parentFile, ".transfer-" + java.util.UUID.randomUUID())
        fun children(f: File) = requireNotNull(f.listFiles()).sortedBy { it.name }
        fun visit(src: File, dst: File, verify: Boolean) {
            tick()
            require(!Files.isSymbolicLink(src.toPath()))
            if (src.isDirectory) {
                val entries = children(src)
                if (verify) require(entries.map { it.name } == children(dst).map { it.name })
                else check(dst.mkdir())
                entries.forEach { visit(it,File(dst,it.name),verify) }
            } else if (verify) {
                require(digest(src.inputStream()) == digest(dst.inputStream())) { "Copy mismatch. Original preserved." }
            } else {
                check(src.isFile && dst.createNewFile())
                src.inputStream().use { input -> dst.outputStream().use { output ->
                    val buf = ByteArray(65536)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf,0,n)
                        tick()
                    }
                    output.fd.sync()
                } }
            }
        }
        try {
            visit(source,temp,false)
            visit(source,temp,true)
            tick()
            Files.move(temp.toPath(),target.toPath())
            if (move) {
                visit(source,target,true)
                check(source.deleteRecursively()) { "Copy saved. Some originals could not be removed." }
            }
        } finally { if (temp.exists()) temp.deleteRecursively() }
    }
}
