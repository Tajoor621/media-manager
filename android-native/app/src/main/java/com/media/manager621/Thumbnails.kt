package com.media.manager621
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.widget.TextView
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import androidx.core.graphics.drawable.toBitmap

private val thumbs=java.util.concurrent.Executors.newFixedThreadPool(2)
internal fun MainActivity.thumbnail(label:TextView,row:DiskRow) {
    val file=row.file
    label.tag=file
    label.setCompoundDrawablesWithIntrinsicBounds(null,null,null,null)
    val ext=file.extension.lowercase()
    if(row.directory || ext !in imageTypes && ext !in setOf("mp4","mkv","webm","pdf","apk"))return
    val generation=listingGeneration
    thumbs.execute {
        if(generation!=listingGeneration)return@execute
        runCatching {
            val roots=storageLocations().mapNotNull{it.directory}
            val volume=containingVolume(file,roots) ?: return@execute
            val dir=cacheDir.resolve("thumbs/"+java.util.UUID.nameUUIDFromBytes(volume.path.toByteArray())).apply{mkdirs()}
            val path=dir.resolve(java.util.UUID.nameUUIDFromBytes("$file:${file.lastModified()}:${row.size}".toByteArray()).toString())
            val image=BitmapFactory.decodeFile(path.path) ?: run {
                val bitmap=when(ext){
                    "pdf"->ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY).use {fd->
                        android.graphics.pdf.PdfRenderer(fd).use {it.pageBitmap(0,128)}
                    }
                    "apk"->packageManager.getPackageArchiveInfo(file.path,0)?.applicationInfo?.apply {
                        sourceDir=file.path;publicSourceDir=file.path
                    }?.loadIcon(packageManager)?.toBitmap(128,128)
                    "mp4","mkv","webm"->android.media.ThumbnailUtils.createVideoThumbnail(file.path,android.provider.MediaStore.Video.Thumbnails.MICRO_KIND)
                    else->decodePicture(Uri.fromFile(file),128)
                } ?: return@execute
                synchronized(thumbs){
                    path.outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
                    trimCache(dir,32L*1024*1024,28L*1024*1024)
                }
                bitmap
            }
            runOnUiThread {
                if(label.tag==file && generation==listingGeneration && !isDestroyed){
                    val size=(42*resources.displayMetrics.density).toInt()
                    label.setCompoundDrawables(BitmapDrawable(resources,image).apply{setBounds(0,0,size,size)},null,null,null)
                }
            }
        }
    }
}

internal fun trimCache(dir:File,limit:Long,target:Long){
    val files=dir.listFiles().orEmpty().filter{it.isFile}
    var bytes=files.sumOf{it.length()}
    if(bytes>limit)for(file in files.sortedBy{it.lastModified()}){
        val size=file.length()
        if(file.delete())bytes-=size
        if(bytes<=target)break
    }
}
