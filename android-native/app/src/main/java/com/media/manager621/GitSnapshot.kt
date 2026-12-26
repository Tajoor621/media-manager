package com.media.manager621
import java.io.File
import java.util.zip.InflaterInputStream

/** Local loose object reader. Never checks out or runs repository content. */
internal class GitSnapshot(folder:File) {
    private val git = folder.resolve(".git").also { require(it.canonicalFile == it.absoluteFile && it.isDirectory) }
    private fun inside(name:String):File = git.resolve(name).also {
        require(it.canonicalFile==it.absoluteFile && it.toPath().normalize().startsWith(git.toPath()))
    }
    private fun ref(name:String):String = inside(name).bufferedReader().use { it.readLine().trim() }
    fun branches():List<String> {
        val head = inside("refs/heads")
        return listOf("HEAD")+head.walkTopDown().onEnter { !java.nio.file.Files.isSymbolicLink(it.toPath()) }
            .filter { it.isFile && it.canonicalFile==it.absoluteFile }.map { it.relativeTo(head).path }.toList()
    }
    fun root(branch:String):String {
        val id = if(branch=="HEAD") ref("HEAD") else "ref: refs/heads/$branch"
        val commit = if(id.startsWith("ref: refs/heads/")) ref(id.removePrefix("ref: ")) else id
        return String(read(commit,"commit")).substringBefore('\n').removePrefix("tree ")
    }
    fun read(id:String,type:String):ByteArray {
        require(id.matches(Regex("[0-9a-f]{40}"))) { "Invalid Git object" }
        val source=inside("objects/"+id.take(2)+"/"+id.drop(2))
        require(source.isFile) { "Object is packed or unavailable. This viewer supports loose Git objects." }
        return InflaterInputStream(source.inputStream()).use { input ->
            val header=StringBuilder()
            while(true) {
                val c=input.read()
                if(c==0)break
                require(c>0&&header.length<64)
                header.append(c.toChar())
            }
            require(header.startsWith("$type "))
            val size=header.toString().substringAfter(" ").toInt()
            require(size in 0..4194304) { "Snapshot preview limit is 4 MiB" }
            ByteArray(size).also { java.io.DataInputStream(input).readFully(it) }
        }
    }
    data class Entry(val name:String,val id:String,val folder:Boolean)
    fun tree(id:String):List<Entry> {
        val bytes=read(id,"tree")
        val result=mutableListOf<Entry>()
        var offset=0
        while(offset<bytes.size) {
            val start=offset
            while(bytes[offset].toInt()!=0)offset++
            val head=String(bytes,start,offset-start,Charsets.UTF_8)
            offset++
            require(offset+20<=bytes.size)
            val hash=bytes.copyOfRange(offset,offset+20).joinToString(""){"%02x".format(it)}
            result.add(Entry(head.substringAfter(" "),hash,head.startsWith("40000 ")))
            offset+=20
        }
        return result
    }
}
