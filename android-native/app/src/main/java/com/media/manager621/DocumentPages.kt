package com.media.manager621

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.widget.*
import android.net.Uri
import android.view.*

internal fun MainActivity.zoom(view: ImageView,swipe:(Int)->Unit={}) {
    fun scale(value:Float){view.scaleX=value.coerceIn(1f,4f);view.scaleY=view.scaleX}
    val pinch=ScaleGestureDetector(this,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(detector:ScaleGestureDetector):Boolean {
            view.pivotX=detector.focusX
            view.pivotY=detector.focusY
            scale(view.scaleX*detector.scaleFactor)
            return true
        }
    })
    val tap=GestureDetector(this,object:GestureDetector.SimpleOnGestureListener(){
        override fun onDown(e:MotionEvent)=true
        override fun onFling(e1:MotionEvent?,e2:MotionEvent,velocityX:Float,velocityY:Float):Boolean {
            if(view.scaleX!=1f || kotlin.math.abs(velocityX)<maxOf(500f,kotlin.math.abs(velocityY)))return false
            swipe(if(velocityX<0)1 else -1);return true
        }
        override fun onDoubleTap(e:MotionEvent):Boolean {
            view.pivotX=e.x;view.pivotY=e.y
            scale(if(view.scaleX>1)1f else 2f)
            return true
        }
    })
    view.setOnTouchListener { _,e ->
        if(e.pointerCount>1)view.parent.requestDisallowInterceptTouchEvent(true)
        pinch.onTouchEvent(e);tap.onTouchEvent(e);true
    }
}

internal fun PdfRenderer.pageBitmap(index:Int,limit:Int):Bitmap=openPage(index).use { page ->
    val ratio=limit.toFloat()/maxOf(page.width,page.height)
    Bitmap.createBitmap((page.width*ratio).toInt().coerceAtLeast(1),(page.height*ratio).toInt().coerceAtLeast(1),Bitmap.Config.ARGB_8888).apply {
        eraseColor(android.graphics.Color.WHITE)
        page.render(this,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
    }
}

internal fun MainActivity.pdf(uri:Uri,index:Int=0) {
    readForScreen({
        requireNotNull(contentResolver.openFileDescriptor(uri,"r")).use { fd ->
            PdfRenderer(fd).use { doc ->
                val pages=(maxOf(0,index-2)..minOf(index+2,doc.pageCount-1)).associateWith { doc.pageBitmap(it,120) }
                Triple(doc.pageCount,doc.pageBitmap(index,1800),pages)
            }
        }
    }) { (count,page,thumbs) ->
        layout("Page ${index+1} / $count")
        button("Back") { previewBack?.invoke() ?: openHome() }
        button("Go to page") { textDialog("Page number") { v -> v.toIntOrNull()?.takeIf { it in 1..count }?.let { pdf(uri,it-1) } } }
        val strip=LinearLayout(this)
        content.addView(strip)
        thumbs.forEach { (i,b) -> strip.addView(ImageView(this).apply {
            setImageBitmap(b);contentDescription="Page ${i+1}";setOnClickListener { pdf(uri,i) }
        },LinearLayout.LayoutParams(0,128,1f)) }
        content.addView(ImageView(this).apply { adjustViewBounds=true;setImageBitmap(page);zoom(this) },LinearLayout.LayoutParams(-1,-2))
    }
}
