package com.media.manager621
import java.io.File
import java.io.RandomAccessFile

internal fun hexPage(file:File,offset:Long):String=RandomAccessFile(file,"r").use { input ->
    input.seek(offset)
    val buffer=ByteArray(1024)
    val n=input.read(buffer)
    buffer.take(n.coerceAtLeast(0)).chunked(8).mapIndexed { i,row ->
        "%08x  ".format(offset+i*8)+row.joinToString(" "){"%02x".format(it)}
    }.joinToString("\n")
}
internal fun MainActivity.hex(file:File,offset:Long=0){
    readForScreen({hexPage(file,offset) to file.length()}){(page,size)->
        layout("Hex · ${file.name}")
        button("Back"){previewBack?.invoke() ?: openHome()}
        if(offset>0)button("Previous"){hex(file,offset-1024)}
        if(offset+1024<size)button("Next"){hex(file,offset+1024)}
        content.addView(android.widget.TextView(this).apply {typeface=android.graphics.Typeface.MONOSPACE;text=page})
    }
}
