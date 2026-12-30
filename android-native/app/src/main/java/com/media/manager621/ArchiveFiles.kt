package com.media.manager621

import java.io.*
import java.util.zip.CRC32
import java.nio.file.Files
import org.apache.commons.compress.archivers.sevenz.*
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.utils.MultiReadOnlySeekableByteChannel

internal val archiveTypes=setOf("zip","apk","7z","001","rar","tar","gz","tgz","xz","bz2","zst")
internal data class Limits(val count:Int=10000,val bytes:Long=268435456,val ratio:Int=100){
    init{require(count in 1..100000 && bytes in 1..(1L shl 40) && ratio in 1..10000)}
    fun check(n:Int,total:Long,input:Long){
        require(n<=count && total in 0..bytes && total<=input.coerceIn(0,bytes)*ratio){"Archive exceeds safety limits"}
    }
}
internal data class Member(val name:String,val size:Long,val crc:Long?,val directory:Boolean,val stream:()->InputStream)
private fun decode(source:File):InputStream{
    val input=source.inputStream().buffered()
    try{
        return when(source.extension.lowercase()){
            "gz","tgz"->java.util.zip.GZIPInputStream(input)
            "xz"->org.tukaani.xz.XZInputStream(input,65536)
            "bz2"->org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream(input,true)
            "zst"->com.github.luben.zstd.ZstdInputStream(input).setLongMax(26)
            else->input
        }
    }catch(e:Throwable){input.close();throw e}
}
private fun segments(source:File):List<File>{
    if(source.extension!="001")return listOf(source)
    return (1..999).asSequence().map{source.resolveSibling(source.nameWithoutExtension+"."+it.toString().padStart(3,'0'))}
        .takeWhile{it.isFile && !Files.isSymbolicLink(it.toPath())}.toList()
}
internal fun <T> archiveFiles(source:File,password:CharArray?=null,limits:Limits=Limits(),action:(List<Member>)->T):T {
    val parts=segments(source)
    require(parts.isNotEmpty() && !Files.isSymbolicLink(source.toPath()))
    val packed=parts.sumOf{it.length()}
    val members=mutableListOf<Member>()
    val seen=mutableSetOf<String>()
    var total=0L
    fun add(raw:String,size:Long,dir:Boolean,crc:Long?=null,read:()->InputStream){
        checkpoint()
        val name=raw.trimEnd('/')
        require(name.split('/').all(::remoteLeaf) && seen.add(name)){"Unsafe or duplicate archive member"}
        require(size in 0..limits.bytes)
        total+=size
        limits.check(seen.size,total,packed)
        members.add(Member(if(dir)"$name/" else name,size,crc,dir,read))
    }
    val ext=if(source.extension=="001")source.nameWithoutExtension.substringAfterLast('.').lowercase() else source.extension.lowercase()
    when(ext){
        "7z"->MultiReadOnlySeekableByteChannel.forFiles(*parts.toTypedArray()).use { channel->
            val builder=SevenZFile.builder().setSeekableByteChannel(channel).setMaxMemoryLimitKiB(65536)
            if(password!=null)builder.setPassword(password)
            builder.get().use { archive ->
                for(item in archive.entries)add(item.name,item.size,item.isDirectory,if(item.hasCrc)item.crcValue else null){archive.getInputStream(item)}
                return action(members)
            }
        }
        "rar"->{
            // UnRAR code may not be used to develop a RAR (WinRAR) compatible archiver.
            val options=com.github.junrar.ArchiveOptions.builder().maxDictionarySize(64L*1024*1024)
            if(password!=null)options.password(password)
            com.github.junrar.Archive(source,options.build()).use { archive->
                for(item in archive.fileHeaders)add(item.fileName.replace('\\','/'),item.fullUnpackSize,item.isDirectory,if(item.hasFileCrc())item.fileCRC.toLong() and 0xffffffffL else null){archive.getInputStream(item)}
                return action(members)
            }
        }
        "tar","tgz","gz","bz2","xz","zst"->{
            if(ext=="tar" || ext=="tgz" || source.nameWithoutExtension.endsWith(".tar",true)){
                TarArchiveInputStream(decode(source)).use { tar->
                    while(true){
                        val item=tar.nextEntry ?: break
                        require(item.isCheckSumOK && !item.isLink && !item.isSymbolicLink && !item.isSparse && (item.isDirectory || item.isFile))
                        val name=item.name.removePrefix("./")
                        if(name.isEmpty() && item.isDirectory)continue
                        add(name,item.size,item.isDirectory){
                            val stream=TarArchiveInputStream(decode(source))
                            try{
                                while(true){
                                    checkpoint()
                                    val next=stream.nextEntry ?: throw EOFException()
                                    if(next.name==item.name)break
                                }
                                stream
                            }catch(e:Throwable){stream.close();throw e}
                        }
                    }
                }
            }else{
                var n=0L
                decode(source).use{input->
                    val buf=ByteArray(65536)
                    while(true){
                        checkpoint()
                        val len=input.read(buf)
                        if(len<0)break
                        n+=len
                        limits.check(1,n,packed)
                    }
                }
                add(source.nameWithoutExtension,n,false){decode(source)}
            }
            return action(members)
        }
        else->net.lingala.zip4j.ZipFile(source).use{zip->
            if(password!=null)zip.setPassword(password)
            for(item in zip.fileHeaders)add(item.fileName,item.uncompressedSize,item.isDirectory,
                if(item.aesExtraDataRecord!=null && item.crc==0L)null else item.crc){zip.getInputStream(item)}
            return action(members)
        }
    }
}

internal enum class Conflict { FAIL,SKIP,RENAME,REPLACE }
internal fun unpack(source:File,parent:File,selection:Set<String>,tick:()->Unit,
    password:CharArray?,limits:Limits,conflict:Conflict):File {
    val base=source.nameWithoutExtension+" extracted"
    var dest=parent.resolve(base)
    if(dest.exists())when(conflict){
        Conflict.SKIP->return dest
        Conflict.FAIL->error("Extraction folder already exists")
        Conflict.RENAME->{var i=2;while(dest.exists())dest=parent.resolve("$base (${i++})")}
        Conflict.REPLACE->require(dest.isDirectory && !Files.isSymbolicLink(dest.toPath()))
    }
    val temp=Files.createTempDirectory(parent.toPath(),".unpack-").toFile()
    try{
        archiveFiles(source,password,limits){entries->
            val chosen=entries.filter{selection.isEmpty() || it.name in selection}
            require(chosen.isNotEmpty() && (selection.isEmpty() || chosen.size==selection.size))
            require(chosen.sumOf{it.size}<=parent.usableSpace){"Insufficient free space"}
            for(entry in chosen){
                tick()
                val out=temp.resolve(entry.name)
                require(out.canonicalFile.toPath().startsWith(temp.canonicalFile.toPath()))
                if(entry.directory){require(out.mkdirs() || out.isDirectory);continue}
                out.parentFile!!.mkdirs()
                check(out.createNewFile())
                val crc=CRC32()
                entry.stream().use {input->out.outputStream().use{output->
                    val buf=ByteArray(65536)
                    var written=0L
                    while(true){
                        tick()
                        val n=input.read(buf)
                        if(n<0)break
                        written+=n
                        require(written<=entry.size)
                        crc.update(buf,0,n)
                        output.write(buf,0,n)
                    }
                    check(written==entry.size && (entry.crc==null || entry.crc==crc.value)){"Archive length or CRC mismatch"}
                    output.fd.sync()
                }}
            }
        }
        tick()
        val backup=if(dest.exists() && conflict==Conflict.REPLACE)parent.resolve(".mm-trash-${System.currentTimeMillis()}-$base") else null
        if(backup!=null)Files.move(dest.toPath(),backup.toPath())
        try{ Files.move(temp.toPath(),dest.toPath()) }catch(e:Exception){
            if(backup!=null && !dest.exists())Files.move(backup.toPath(),dest.toPath())
            throw e
        }
        return dest
    }finally{if(temp.exists())temp.deleteRecursively()}
}
internal fun unpack(source:File,parent:File,selection:Set<String>,tick:()->Unit)=
    unpack(source,parent,selection,tick,null,Limits(),Conflict.FAIL)

internal fun writeSeven(files:List<File>,dest:File){
    require(!dest.exists())
    val tmp=Files.createTempFile(dest.parentFile!!.toPath(),".seven-",".tmp").toFile()
    try{
        SevenZOutputFile(tmp).use { out->
            fun visit(f:File,path:String){
                checkpoint()
                require(!Files.isSymbolicLink(f.toPath()) && f!=tmp)
                out.putArchiveEntry(out.createArchiveEntry(f,path))
                if(f.isFile)f.inputStream().use{input->
                    val buf=ByteArray(65536)
                    while(true){
                        checkpoint()
                        val n=input.read(buf)
                        if(n<0)break
                        out.write(buf,0,n)
                    }
                }
                out.closeArchiveEntry()
                if(f.isDirectory)requireNotNull(f.listFiles()).forEach{visit(it,"$path/${it.name}")}
            }
            files.forEach{visit(it,it.name)}
        }
        checkpoint()
        Files.move(tmp.toPath(),dest.toPath())
    }finally{tmp.delete()}
}
