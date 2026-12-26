package com.media.manager621

import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import org.apache.commons.compress.archivers.sevenz.SevenZFile

internal data class Member(val name:String,val size:Long,val stream:()->InputStream)
internal fun <T> archiveFiles(source:File, action:(List<Member>)->T):T {
    val members = mutableListOf<Member>()
    val seen = mutableSetOf<String>()
    var total = 0L
    fun add(name:String, size:Long, dir:Boolean, read:()->InputStream) {
        require(name.trimEnd('/').split('/').all(::remoteLeaf) && !name.startsWith('/')) { "Unsafe entry" }
        require(seen.add(name) && size in 0L..268435456L)
        total += size
        checkZip(seen.size,total,source.length())
        if(!dir)members.add(Member(name,size,read))
    }
    if (source.extension.equals("7z",true)) {
        SevenZFile.builder().setFile(source).setMaxMemoryLimitKiB(65536).get().use { archive ->
            for (item in archive.entries) add(item.name,item.size,item.isDirectory) { archive.getInputStream(item) }
            return action(members)
        }
    }
    ZipFile(source).use { archive ->
        for (item in archive.entries()) add(item.name,item.size,item.isDirectory) { archive.getInputStream(item) }
        return action(members)
    }
}

internal fun unpack(source:File,parent:File,selection:Set<String>,tick:()->Unit):File {
    val dest=parent.resolve(source.nameWithoutExtension+" extracted")
    require(!dest.exists()) { "Extraction folder already exists" }
    val temp=java.nio.file.Files.createTempDirectory(parent.toPath(),".unpack-").toFile()
    try {
        archiveFiles(source) { entries ->
            val chosen=if(selection.isEmpty()) entries else entries.filter { it.name in selection }
            require(chosen.isNotEmpty() && (selection.isEmpty() || chosen.size == selection.size))
            for (entry in chosen) {
                tick()
                val out=temp.resolve(entry.name)
                require(out.canonicalFile.toPath().startsWith(temp.canonicalFile.toPath()))
                out.parentFile!!.mkdirs()
                check(out.createNewFile())
                entry.stream().use { input -> out.outputStream().use { output ->
                    val buf=ByteArray(65536)
                    var written=0L
                    while(true) {
                        tick()
                        val n=input.read(buf)
                        if(n<0)break
                        written+=n
                        require(written<=entry.size)
                        output.write(buf,0,n)
                    }
                    check(written==entry.size)
                    output.fd.sync()
                } }
            }
        }
        tick()
        java.nio.file.Files.move(temp.toPath(),dest.toPath())
        return dest
    } finally { if(temp.exists())temp.deleteRecursively() }
}
