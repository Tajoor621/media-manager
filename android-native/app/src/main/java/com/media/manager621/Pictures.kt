package com.media.manager621
import java.io.File
import android.graphics.*
import android.net.Uri

internal val imageTypes=setOf("png","webp","jpg","jpeg","gif","heic","avif","bmp")
private val pictures=object:android.util.LruCache<String,Bitmap>(24*1024*1024){
    override fun sizeOf(key:String,value:Bitmap)=value.byteCount
}
internal fun MainActivity.decodePicture(uri:Uri,target:Int):Bitmap {
    val key="$uri:$target:"+if(uri.scheme=="file") File(requireNotNull(uri.path)).lastModified() else ""
    val cached=if(uri.scheme=="file")pictures.get(key) else null
    if(cached!=null)return cached
    val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true}
    contentResolver.openInputStream(uri)?.use {BitmapFactory.decodeStream(it,null,bounds)}
    checkpoint()
    val opts=BitmapFactory.Options().apply {inSampleSize=imageSample(bounds.outWidth,bounds.outHeight,target)}
    val result=requireNotNull(contentResolver.openInputStream(uri)?.use {BitmapFactory.decodeStream(it,null,opts)})
    if(uri.scheme=="file" && target>256)pictures.put(key,result)
    return result
}
internal fun neighbors(file:File):Map<Int,File>{
    val all=file.parentFile?.listFiles().orEmpty().filter {
        it.extension.lowercase() in imageTypes && !it.name.startsWith(".") && it.isFile && !java.nio.file.Files.isSymbolicLink(it.toPath())
    }.sortedBy {it.name.lowercase()}
    val i=all.indexOf(file)
    return if(i<0)emptyMap() else listOf(-1,1).mapNotNull {d->all.getOrNull(i+d)?.let{d to it}}.toMap()
}
