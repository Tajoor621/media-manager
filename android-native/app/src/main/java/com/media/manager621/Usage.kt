package com.media.manager621
import java.io.File
import java.nio.file.Files

internal data class Usage(val file:File,val bytes:Long,val modified:Long)
internal data class Scan(val largest:List<Usage>,val old:List<Usage>,val buckets:List<Usage>)
internal fun scanSpace(folder:File,now:Long,tick:()->Unit):Scan {
    val largest=java.util.PriorityQueue<Usage>(compareBy {it.bytes})
    val old=java.util.PriorityQueue<Usage>(compareBy {it.bytes})
    val buckets=mutableListOf<Usage>()
    fun visit(f:File):Long {
        tick()
        if(Files.isSymbolicLink(f.toPath()) || f.name.startsWith(".mm-trash-"))return 0
        if(f.isFile) {
            val item=Usage(f,f.length(),f.lastModified())
            largest.add(item)
            if(largest.size>100)largest.poll()
            if(item.bytes>=10485760L && item.modified>0 && now-item.modified>=15552000000L){
                old.add(item)
                if(old.size>100)old.poll()
            }
            return item.bytes
        }
        return f.listFiles()?.sumOf {visit(it)} ?: 0L
    }
    for(f in requireNotNull(folder.listFiles())) {
        val bytes=visit(f)
        if(bytes>0)buckets.add(Usage(f,bytes,0))
    }
    return Scan(largest.sortedByDescending {it.bytes},old.sortedByDescending {it.bytes},buckets.sortedByDescending {it.bytes})
}
