package com.media.manager621
import java.io.File
import android.graphics.*
import android.view.View
import java.util.concurrent.atomic.AtomicBoolean

internal fun MainActivity.spaceScreen(folder:File) {
    layout("Storage usage",compact=true)
    val cancel=AtomicBoolean()
    val gen=listingGeneration
    button("Stop and return") {cancel.set(true);browseInternal(folder)}
    note("Readable files only. Trash, links and inaccessible folders are excluded.")
    readForScreen({scanSpace(folder,System.currentTimeMillis()){
        if(cancel.get() || listingGeneration!=gen)throw java.io.InterruptedIOException()
    }}) { scan ->
        val groups=scan.buckets.take(24)
        content.addView(object:View(this){
            val paint=Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(canvas:Canvas){
                val rect=RectF(0f,0f,width.toFloat(),height.toFloat())
                var remaining=groups.sumOf { it.bytes }.toDouble()
                groups.forEachIndexed { i,item ->
                    val tile=RectF(rect)
                    val fraction=(item.bytes/remaining).toFloat()
                    if(rect.width()>rect.height()) {
                        tile.right=rect.left+rect.width()*fraction
                        rect.left=tile.right
                    } else {
                        tile.bottom=rect.top+rect.height()*fraction
                        rect.top=tile.bottom
                    }
                    remaining-=item.bytes
                    tile.inset(2f,2f)
                    paint.color=Color.HSVToColor(floatArrayOf((i*47%360).toFloat(),0.52f,0.43f))
                    canvas.drawRoundRect(tile,8f,8f,paint)
                    canvas.save()
                    canvas.clipRect(tile)
                    paint.color=Color.WHITE;paint.textSize=14*resources.displayMetrics.scaledDensity
                    canvas.drawText(item.file.name,tile.left+8,tile.top+paint.textSize+6,paint)
                    canvas.drawText(formatSize(item.bytes),tile.left+8,tile.top+2*paint.textSize+12,paint)
                    canvas.restore()
                }
            }
        },-1,(resources.displayMetrics.density*240).toInt())
        note("Map of the largest 24 children · Tap a file to review moving it to trash")
        fun section(title:String,rows:List<Usage>) {
            note(title)
            lazyFiles(content,rows){ item ->
                text=formatSize(item.bytes)+" · "+item.file.relativeTo(folder).path
                setOnClickListener { confirmTrash(local=item.file) }
            }
        }
        section("100 largest files",scan.largest)
        section("At least 10 MiB and 180 days old",scan.old)
    }
}
