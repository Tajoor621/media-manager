package com.media.manager621

import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.media.manager621.core.files.AtomicFiles
import java.io.File

internal fun MainActivity.sendFiles(files:List<File>, install:Boolean=false, cleanup:File?=null) {
    val streams=ArrayList<Uri>()
    val pending=cacheDir.resolve("shared")
    changeFile({
        require(files.isNotEmpty())
        pending.listFiles()?.filter {it.lastModified()<System.currentTimeMillis()-86400000L}?.forEach { checkpoint(); it.deleteRecursively() }
        val dir=cacheDir.resolve("shared/${java.util.UUID.randomUUID()}")
        check(dir.mkdirs())
        try {
            files.forEachIndexed { index,file ->
                require(file.isFile && !java.nio.file.Files.isSymbolicLink(file.toPath()))
                val copy=dir.resolve("$index/${file.name}")
                check(copy.parentFile!!.mkdir())
                AtomicFiles.copy(file,copy,false,::checkpoint)
                streams.add(FileProvider.getUriForFile(this,"$packageName.fileprovider",copy))
            }
        } catch(e:Exception){dir.deleteRecursively();throw e} finally {cleanup?.deleteRecursively()}
    }) {
        val intent=when {
            install -> Intent(Intent.ACTION_VIEW).setDataAndType(streams.single(),"application/vnd.android.package-archive")
            streams.size==1 -> Intent(Intent.ACTION_SEND).setType(if(files.single().extension=="apk")"application/vnd.android.package-archive" else "*/*").putExtra(Intent.EXTRA_STREAM,streams.single())
            else -> Intent(Intent.ACTION_SEND_MULTIPLE).setType("*/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM,streams)
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { startActivity(Intent.createChooser(intent,"Open with")) }.onFailure { error("No compatible app available") }
    }
}
