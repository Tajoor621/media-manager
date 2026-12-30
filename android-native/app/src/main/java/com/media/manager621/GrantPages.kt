package com.media.manager621

import android.net.Uri
import android.os.CancellationSignal
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.view.View
import android.widget.*
import androidx.documentfile.provider.DocumentFile

internal data class GrantChild(val id:String,val name:String,val type:String,val size:Long)
internal fun <T> readPage(start:Int,read:()->T?):List<T>{
    require(start>=0)
    repeat(start){read() ?: return emptyList()}
    val values=mutableListOf<T>()
    repeat(65){values.add(read() ?: return values)}
    return values
}

internal fun MainActivity.grantPage(box:LinearLayout,tree:Uri,id:String,start:Int=0){
    val generation=listingGeneration
    val stop=CancellationSignal()
    val job=listingExecutor.submit {
        val result=runCatching{
            val current=contentResolver.persistedUriPermissions.filter{it.isReadPermission}.map{it.uri.toString()}.toSet()
            require(activeGrant(tree.toString(),current)){"Grant revoked"}
            val children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,id)
            val columns=arrayOf(Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE,Document.COLUMN_SIZE)
            requireNotNull(contentResolver.query(children,columns,null,null,null,stop)).use{cursor->
                readPage(start){
                    stop.throwIfCanceled()
                    if(cursor.moveToNext())GrantChild(cursor.getString(0),cursor.getString(1)?:"Unnamed",cursor.getString(2)?:"application/octet-stream",cursor.getLong(3)) else null
                }
            }
        }
        runOnUiThread{
            if(stop.isCanceled || generation!=listingGeneration || !box.isAttachedToWindow)return@runOnUiThread
            fun add(label:String,click:()->Unit){
                box.addView(Button(this).apply{isAllCaps=false;text=label;setOnClickListener{click()}})
            }
            result.onSuccess {rows->
                if(start==0 && id==DocumentsContract.getTreeDocumentId(tree))add("Manage approved folder"){
                    currentFolder=DocumentFile.fromTreeUri(this,tree)
                    render()
                }
                if(rows.isEmpty())box.addView(TextView(this).apply{text="Empty folder"})
                rows.take(64).forEach{row->
                    if(row.type==Document.MIME_TYPE_DIR)treeBranch(box,row.name){grantPage(it,tree,row.id)}
                    else add(row.name){
                        previewBack={showVolumes()}
                        openFile(DocumentsContract.buildDocumentUriUsingTree(tree,row.id),row.name,row.type,row.size)
                    }
                }
                if(rows.size>64)treeBranch(box,"More…"){grantPage(it,tree,id,start+64)}
            }.onFailure{add("Access unavailable · choose again"){folderPicker.launch(null)}}
        }
    }
    box.addOnAttachStateChangeListener(object:View.OnAttachStateChangeListener{
        override fun onViewAttachedToWindow(v:View){}
        override fun onViewDetachedFromWindow(v:View){stop.cancel();job.cancel(true)}
    })
}
