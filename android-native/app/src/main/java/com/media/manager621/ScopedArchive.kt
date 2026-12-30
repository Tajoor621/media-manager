package com.media.manager621

import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.media.manager621.core.files.AtomicFiles
import com.media.manager621.core.files.SafFileRepository
import java.io.File

internal fun archiveCacheName(name:String):String{
    require(remoteLeaf(name) && name.substringAfterLast('.').lowercase() in archiveTypes)
    return name
}

internal fun MainActivity.scopedArchive(uri:Uri,name:String,length:Long){
    val base=cacheDir.resolve("archive-imports")
    val dir=base.resolve(java.util.UUID.randomUUID().toString())
    changeFile({
        archiveCacheName(name)
        require(dir.mkdirs())
        try{
            base.listFiles()?.filter{it!=dir && it.lastModified()<System.currentTimeMillis()-86400000L}
                ?.forEach{it.deleteRecursively()}
            val available=dir.usableSpace-16777216
            require(length<=available){"Insufficient cache space"}
            AtomicFiles.save(dir.resolve(name)){out->
                requireNotNull(contentResolver.openInputStream(uri)).use{input->
                    var total=0L
                    val buf=ByteArray(65536)
                    while(true){
                        checkpoint()
                        val n=input.read(buf)
                        if(n<0)break
                        total+=n
                        require(total<=available){"Insufficient cache space"}
                        out.write(buf,0,n)
                    }
                    require(length<=0 || total==length){"Incomplete archive"}
                }
            }
        }catch(e:Throwable){dir.deleteRecursively();throw e}
    }){archiveScreen(dir.resolve(name))}
}

internal fun MainActivity.isScopedArchive(file:File)=file.parentFile?.parentFile==cacheDir.resolve("archive-imports") &&
    file.parentFile?.name?.length==36 && file.canonicalFile==file

internal fun MainActivity.exportArchive(source:File,dest:DocumentFile,keys:Set<String>,limits:Limits,password:CharArray?){
    changeFile({
        val tmp=java.nio.file.Files.createTempDirectory(cacheDir.toPath(),"archive-export-").toFile()
        try{
            val output=unpack(source,tmp,keys,::checkpoint,password,limits,Conflict.FAIL)
            val provider=SafFileRepository(contentResolver)
            val staged=provider.createDirectory(dest,"staged-"+java.util.UUID.randomUUID())
            try{
                fun copy(folder:File,parent:DocumentFile){
                    for(item in requireNotNull(folder.listFiles())){
                        checkpoint()
                        if(item.isDirectory)copy(item,provider.createDirectory(parent,item.name))
                        else provider.copyFile(Uri.fromFile(item),parent,item.name,"application/octet-stream",::checkpoint)
                    }
                }
                copy(output,staged)
                checkpoint()
                require(dest.findFile(output.name)==null && staged.renameTo(output.name)){"Provider could not publish without overwriting"}
            }catch(e:Throwable){staged.delete();throw e}
        }finally{password?.fill('\u0000');tmp.deleteRecursively()}
    }){toast("Extracted to approved folder")}
}
